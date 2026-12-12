package br.com.mirante.processos.app;

import br.com.mirante.monitoramento.app.SessoesPublicas;
import br.com.mirante.monitoramento.app.SessoesPublicas.SessaoRef;
import br.com.mirante.processos.domain.ProcessoSo;
import br.com.mirante.processos.domain.ReconhecedorDeAgente;
import br.com.mirante.processos.domain.ReconhecedorDeAgente.Reconhecido;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

/**
 * A cada poucos segundos, encontra os processos dos agentes (pelos reconhecedores de cada adaptador), soma CPU e
 * memória do processo e dos descendentes, guarda em memória para o Mapa e grava amostras de tempos em tempos. Também
 * liga sessões entre ferramentas pela árvore de processos (ex.: um {@code codex exec} filho de um {@code claude}).
 */
@Service
public class MonitorProcessos {

    private static final Logger log = LoggerFactory.getLogger(MonitorProcessos.class);
    private static final int TAMANHO_HISTORICO = 60;

    /** Uma amostra do processo de uma sessão. */
    public record Amostra(Instant quando, double cpu, long memoriaKb) {}

    /** Situação atual do processo de uma sessão. */
    public record Metrica(
            long pid, double cpu, long memoriaKb, int processos, Instant vistoEm, List<Amostra> historico) {}

    private record Achado(ProcessoSo processo, Reconhecido reconhecido, ReconhecedorDeAgente reconhecedor) {}

    private final ConfiguracaoProcessos config;
    private final LeitorProc leitor;
    private final List<ReconhecedorDeAgente> reconhecedores;
    private final SessoesPublicas sessoes;
    private final JdbcClient jdbc;
    private final Map<Long, Metrica> metricas = new ConcurrentHashMap<>();
    private final Map<Long, Deque<Amostra>> historicos = new HashMap<>();
    private Map<Long, Long> ticksAnteriores = Map.of();
    private Instant leituraAnterior;
    private Instant ultimaGravacao = Instant.EPOCH;

    MonitorProcessos(
            ConfiguracaoProcessos config,
            List<ReconhecedorDeAgente> reconhecedores,
            SessoesPublicas sessoes,
            JdbcClient jdbc) {
        this.config = config;
        this.leitor = new LeitorProc(config.raiz());
        this.reconhecedores = reconhecedores;
        this.sessoes = sessoes;
        this.jdbc = jdbc;
    }

    /** Métrica do processo da sessão, se ele foi visto na última leitura. */
    public Optional<Metrica> daSessao(long sessaoId) {
        Metrica m = metricas.get(sessaoId);
        if (m == null || m.vistoEm().isBefore(Instant.now().minusSeconds(config.intervaloSegundos() * 3 + 5))) {
            return Optional.empty();
        }
        return Optional.of(m);
    }

    public boolean ativo() {
        return config.ativo() && leitor.disponivel();
    }

    /** PIDs vivos de uma sessão (processo raiz reconhecido), usados pela retomada para não duplicar execução. */
    public boolean temProcessoVivo(long sessaoId) {
        return daSessao(sessaoId).isPresent();
    }

    @Scheduled(fixedDelayString = "${mirante.processos.intervalo-segundos:5}", timeUnit = TimeUnit.SECONDS)
    public synchronized void coletar() {
        if (!ativo()) {
            return;
        }
        try {
            coletarAgora(Instant.now());
        } catch (RuntimeException e) {
            log.warn("Falha ao ler os processos", e);
        }
    }

    void coletarAgora(Instant agora) {
        List<ProcessoSo> todos = leitor.listar();
        Map<Long, ProcessoSo> porPid = new HashMap<>();
        Map<Long, List<ProcessoSo>> filhos = new HashMap<>();
        for (ProcessoSo p : todos) {
            porPid.put(p.pid(), p);
            filhos.computeIfAbsent(p.ppid(), k -> new ArrayList<>()).add(p);
        }
        Map<Long, Achado> achados = new HashMap<>();
        for (ProcessoSo p : todos) {
            for (ReconhecedorDeAgente r : reconhecedores) {
                var rec = r.reconhecer(p);
                if (rec.isPresent()) {
                    achados.put(p.pid(), new Achado(p, rec.get(), r));
                    break;
                }
            }
        }
        // Só o mais alto de cada ferramenta (ex.: o wrapper node do codex e o binário nativo filho são um só).
        List<Achado> raizes = achados.values().stream()
                .filter(a -> ancestralDaMesmaFerramenta(a, achados, porPid) == null)
                .toList();
        Set<Long> pidsRaiz = new HashSet<>();
        raizes.forEach(r -> pidsRaiz.add(r.processo().pid()));
        double segundos = leituraAnterior == null
                ? 0
                : Math.max(0.5, Duration.between(leituraAnterior, agora).toMillis() / 1000.0);
        Map<Long, Long> ticksAgora = new HashMap<>();
        Map<Long, Long> pidPorSessao = new HashMap<>();
        Set<Long> vistas = new HashSet<>();
        for (Achado a : raizes) {
            Optional<SessaoRef> sessao = sessaoDe(a);
            if (sessao.isEmpty()) {
                continue;
            }
            long id = sessao.get().id();
            if (!vistas.add(id)) {
                continue; // dois processos para a mesma sessão: fica o primeiro
            }
            pidPorSessao.put(id, a.processo().pid());
            List<ProcessoSo> arvore = descendentes(a.processo(), filhos, pidsRaiz);
            long ticks = 0;
            long memoria = 0;
            for (ProcessoSo p : arvore) {
                ticks += p.ticksCpu();
                memoria += p.memoriaKb();
                ticksAgora.put(p.pid(), p.ticksCpu());
            }
            double cpu = 0;
            if (segundos > 0) {
                long delta = 0;
                for (ProcessoSo p : arvore) {
                    Long antes = ticksAnteriores.get(p.pid());
                    delta += antes == null ? 0 : Math.max(0, p.ticksCpu() - antes);
                }
                cpu = delta * 100.0 / LeitorProc.TICKS_POR_SEGUNDO / segundos;
            }
            Deque<Amostra> h = historicos.computeIfAbsent(id, k -> new ArrayDeque<>());
            h.addLast(new Amostra(agora, cpu, memoria));
            while (h.size() > TAMANHO_HISTORICO) {
                h.removeFirst();
            }
            metricas.put(id, new Metrica(a.processo().pid(), cpu, memoria, arvore.size(), agora, List.copyOf(h)));
        }
        historicos.keySet().retainAll(vistas);
        metricas.keySet().retainAll(vistas);
        ticksAnteriores = ticksAgora;
        leituraAnterior = agora;
        vincularEntreFerramentas(raizes, porPid, achados, pidPorSessao);
        if (Duration.between(ultimaGravacao, agora).getSeconds() >= config.gravarACadaSegundos()) {
            gravar(agora, pidPorSessao);
            ultimaGravacao = agora;
        }
    }

    private Optional<SessaoRef> sessaoDe(Achado a) {
        String id = a.reconhecido().idSessao();
        if (id != null) {
            return sessoes.porIdExterno(id);
        }
        // Sem id na linha de comando: a sessão mais recente da mesma ferramenta no mesmo diretório.
        String dir = a.processo().diretorio();
        if (dir == null) {
            return Optional.empty();
        }
        return jdbc.sql("""
                        SELECT s.id_externo FROM sessoes s JOIN fontes f ON f.id = s.fonte_id
                        WHERE f.tipo = ? AND s.diretorio = ? AND s.status <> 'ENCERRADA'
                        ORDER BY s.ultima_atividade_em DESC LIMIT 1""")
                .params(a.reconhecido().tipoFonte(), dir)
                .query(String.class)
                .optional()
                .flatMap(sessoes::porIdExterno);
    }

    private static Achado ancestralDaMesmaFerramenta(
            Achado a, Map<Long, Achado> achados, Map<Long, ProcessoSo> porPid) {
        Set<Long> visitados = new HashSet<>();
        long pai = a.processo().ppid();
        while (pai > 1 && visitados.add(pai)) {
            Achado acima = achados.get(pai);
            if (acima != null) {
                return acima.reconhecido().tipoFonte().equals(a.reconhecido().tipoFonte()) ? acima : null;
            }
            ProcessoSo p = porPid.get(pai);
            if (p == null) {
                return null;
            }
            pai = p.ppid();
        }
        return null;
    }

    /** O processo e seus descendentes, sem entrar em outro agente raiz (ele é contado na própria sessão). */
    private static List<ProcessoSo> descendentes(
            ProcessoSo raiz, Map<Long, List<ProcessoSo>> filhos, Set<Long> pidsRaiz) {
        List<ProcessoSo> lista = new ArrayList<>();
        Deque<ProcessoSo> pilha = new ArrayDeque<>();
        pilha.push(raiz);
        Set<Long> visitados = new HashSet<>();
        while (!pilha.isEmpty()) {
            ProcessoSo p = pilha.pop();
            if (!visitados.add(p.pid())) {
                continue;
            }
            lista.add(p);
            for (ProcessoSo f : filhos.getOrDefault(p.pid(), List.of())) {
                if (!pidsRaiz.contains(f.pid())) {
                    pilha.push(f);
                }
            }
        }
        return lista;
    }

    /** Agente reconhecido abaixo de outro agente de outra ferramenta: a sessão de baixo é filha da de cima. */
    private void vincularEntreFerramentas(
            List<Achado> raizes,
            Map<Long, ProcessoSo> porPid,
            Map<Long, Achado> achados,
            Map<Long, Long> pidPorSessao) {
        Map<Long, Long> sessaoPorPid = new HashMap<>();
        pidPorSessao.forEach((sessao, pid) -> sessaoPorPid.put(pid, sessao));
        for (Achado a : raizes) {
            Long filha = sessaoPorPid.get(a.processo().pid());
            if (filha == null) {
                continue;
            }
            Set<Long> visitados = new HashSet<>();
            long pai = a.processo().ppid();
            while (pai > 1 && visitados.add(pai)) {
                Long sessaoPai = sessaoPorPid.get(pai);
                if (sessaoPai != null) {
                    if (!sessaoPai.equals(filha)) {
                        sessoes.vincular(filha, sessaoPai, a.reconhecedor().nomeComando());
                    }
                    break;
                }
                ProcessoSo p = porPid.get(pai);
                if (p == null) {
                    break;
                }
                pai = p.ppid();
            }
        }
    }

    private void gravar(Instant agora, Map<Long, Long> pidPorSessao) {
        Timestamp quando = Timestamp.from(agora);
        for (var e : pidPorSessao.entrySet()) {
            Metrica m = metricas.get(e.getKey());
            if (m == null) {
                continue;
            }
            jdbc.sql("""
                    INSERT INTO processos_amostras (sessao_id, pid, cpu, memoria_kb, processos, coletado_em)
                    VALUES (?, ?, ?, ?, ?, ?)""")
                    .params(
                            e.getKey(),
                            m.pid(),
                            BigDecimal.valueOf(Math.min(m.cpu(), 99999)).setScale(2, RoundingMode.HALF_UP),
                            m.memoriaKb(),
                            m.processos(),
                            quando)
                    .update();
        }
        jdbc.sql("DELETE FROM processos_amostras WHERE coletado_em < ?")
                .param(Timestamp.from(agora.minus(Duration.ofHours(config.horasDeRetencao()))))
                .update();
    }
}
