package br.com.mirante.retomada.app;

import br.com.mirante.ingestao.app.RegistroCotas;
import br.com.mirante.monitoramento.app.SessoesPublicas;
import br.com.mirante.monitoramento.app.SessoesPublicas.SessaoRef;
import br.com.mirante.monitoramento.domain.AtividadeRegistrada;
import br.com.mirante.monitoramento.domain.LimiteDeUsoAtingido;
import br.com.mirante.processos.app.MonitorProcessos;
import br.com.mirante.retomada.domain.ComandoDeRetomada;
import br.com.mirante.retomada.domain.StatusRetomada;
import br.com.mirante.shared.auditoria.Auditor;
import br.com.mirante.shared.erro.RegraNegocioException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Sentinela de retomada: quando uma sessão para por limite de uso, agenda a continuação para quando a cota voltar
 * (mais uma margem) e, no horário, roda o comando de retomada do adaptador na pasta da sessão. Ligada por padrão em
 * cada sessão; respeita um limite de tentativas e não roda se a sessão já voltou ou se o agente ainda está aberto.
 */
@Service
public class SentinelaRetomada {

    private static final Logger log = LoggerFactory.getLogger(SentinelaRetomada.class);
    private static final Pattern ID_VALIDO = Pattern.compile("[A-Za-z0-9][A-Za-z0-9-]{7,119}");
    private static final String ENTIDADE = "Retomada";

    /** Situação da retomada mais recente de uma sessão, para a tela. */
    public record Situacao(
            UUID id,
            StatusRetomada status,
            String motivo,
            Instant retomarEm,
            int tentativa,
            String comando,
            String saida,
            Integer codigoSaida,
            Instant concluidaEm) {}

    private final ConfiguracaoRetomada config;
    private final JdbcClient jdbc;
    private final SessoesPublicas sessoes;
    private final RegistroCotas cotas;
    private final MonitorProcessos processos;
    private final ExecutorLocal executor;
    private final ManterAcordado acordado;
    private final Auditor auditor;
    private final ApplicationEventPublisher publicador;
    private final TransactionTemplate transacao;
    private final Map<String, ComandoDeRetomada> comandos;
    private final boolean local;

    SentinelaRetomada(
            ConfiguracaoRetomada config,
            JdbcClient jdbc,
            SessoesPublicas sessoes,
            RegistroCotas cotas,
            MonitorProcessos processos,
            ExecutorLocal executor,
            ManterAcordado acordado,
            Auditor auditor,
            ApplicationEventPublisher publicador,
            PlatformTransactionManager transacoes,
            List<ComandoDeRetomada> comandos,
            @Value("${server.address:}") String endereco) {
        this.config = config;
        this.jdbc = jdbc;
        this.sessoes = sessoes;
        this.cotas = cotas;
        this.processos = processos;
        this.executor = executor;
        this.acordado = acordado;
        this.auditor = auditor;
        this.publicador = publicador;
        this.transacao = new TransactionTemplate(transacoes);
        this.comandos = comandos.stream().collect(Collectors.toMap(ComandoDeRetomada::tipoFonte, Function.identity()));
        this.local = escutaSoLocal(endereco);
        if (!local) {
            log.warn(
                    "Retomada automática em modo simulação: a aplicação não está escutando só em localhost ({})",
                    endereco);
        }
    }

    static boolean escutaSoLocal(String endereco) {
        if (endereco == null || endereco.isBlank()) {
            return false;
        }
        try {
            return InetAddress.getByName(endereco).isLoopbackAddress();
        } catch (UnknownHostException e) {
            return false;
        }
    }

    /** Executa comandos de verdade? (ligado na configuração e escutando só em localhost) */
    public boolean executaComandos() {
        return config.executar() && local;
    }

    public int maxTentativas() {
        return config.maxTentativas();
    }

    // ---------- agendamento ----------

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void aoAtingirLimite(LimiteDeUsoAtingido e) {
        if (!config.ativo()
                || e.ocorridoEm()
                        .isBefore(Instant.now().minus(Duration.ofHours(config.ignorarLimitesComMaisDeHoras())))) {
            return;
        }
        SessaoRef sessao = sessoes.porId(e.sessaoId()).orElse(null);
        if (sessao == null || !sessao.retomadaAtiva()) {
            return;
        }
        boolean jaTratada = jdbc.sql("""
                        SELECT count(*) > 0 FROM retomadas WHERE sessao_id = ?
                          AND (status IN ('AGUARDANDO', 'EXECUTANDO') OR created_at >= ?)""")
                .params(sessao.id(), Timestamp.from(e.ocorridoEm()))
                .query(Boolean.class)
                .single();
        if (jaTratada) {
            return;
        }
        int tentativa = 1
                + jdbc.sql("""
                        SELECT count(*) FROM retomadas WHERE sessao_id = ? AND created_at >= ?
                          AND status IN ('CONCLUIDA', 'FALHOU')""")
                        .params(sessao.id(), Timestamp.from(Instant.now().minus(Duration.ofHours(12))))
                        .query(Integer.class)
                        .single();
        String motivo = e.motivo() == null ? "Limite de uso atingido" : e.motivo();
        if (tentativa > config.maxTentativas()) {
            inserir(
                    sessao.id(),
                    StatusRetomada.CANCELADA,
                    "Limite de " + config.maxTentativas() + " tentativas em 12 h atingido. " + motivo,
                    Instant.now(),
                    tentativa);
        } else {
            inserir(
                    sessao.id(),
                    StatusRetomada.AGUARDANDO,
                    motivo,
                    horarioDeRetomada(sessao, e.retomarEm()),
                    tentativa);
        }
        publicador.publishEvent(new AtividadeRegistrada(sessao.publicId()));
    }

    private Instant horarioDeRetomada(SessaoRef sessao, Instant informado) {
        Instant base = informado;
        if (base == null) {
            base = cotas.daFonte(sessao.fonteId()).stream()
                    .filter(c -> c.resetaEm() != null
                            && c.resetaEm().isAfter(Instant.now())
                            && c.percentualUsado().doubleValue() >= 100)
                    .map(RegistroCotas.Cota::resetaEm)
                    .max(Instant::compareTo)
                    .orElse(Instant.now().plus(Duration.ofHours(1)));
        }
        return base.plus(Duration.ofMinutes(config.margemMinutos()));
    }

    private void inserir(long sessaoId, StatusRetomada status, String motivo, Instant retomarEm, int tentativa) {
        jdbc.sql("""
                INSERT INTO retomadas (sessao_id, status, motivo, retomar_em, tentativa)
                VALUES (?, ?, ?, ?, ?)""")
                .params(sessaoId, status.name(), cortar(motivo, 500), Timestamp.from(retomarEm), tentativa)
                .update();
    }

    // ---------- execução ----------

    @EventListener(ApplicationReadyEvent.class)
    void aoIniciar() {
        jdbc.sql("""
                UPDATE retomadas SET status = 'FALHOU', concluida_em = now(), updated_at = now(),
                    motivo = 'O Mirante reiniciou durante a execução; confira a sessão.'
                WHERE status = 'EXECUTANDO'""").update();
    }

    @Scheduled(
            fixedDelayString = "${mirante.retomada.intervalo-segundos:30}",
            timeUnit = TimeUnit.SECONDS,
            initialDelay = 20)
    public void verificar() {
        if (!config.ativo()) {
            return;
        }
        List<Long> vencidas = jdbc.sql("SELECT id FROM retomadas WHERE status = 'AGUARDANDO' AND retomar_em <= now()"
                        + " ORDER BY retomar_em")
                .query(Long.class)
                .list();
        for (Long id : vencidas) {
            try {
                transacao.executeWithoutResult(s -> executar(id, false));
            } catch (RuntimeException e) {
                log.warn("Falha ao retomar (retomada {})", id, e);
                atualizar(id, StatusRetomada.FALHOU, "Erro ao retomar: " + e.getMessage(), null, null);
            }
        }
        if (config.manterAcordado()) {
            boolean aguardando = jdbc.sql("SELECT count(*) > 0 FROM retomadas WHERE status = 'AGUARDANDO'")
                    .query(Boolean.class)
                    .single();
            acordado.definir(aguardando);
        }
    }

    private void executar(long id, boolean forcado) {
        var linha = jdbc.sql("SELECT sessao_id, status, public_id FROM retomadas WHERE id = ? FOR UPDATE")
                .param(id)
                .query((rs, n) -> new Object[] {rs.getLong(1), rs.getString(2), rs.getObject(3, UUID.class)})
                .single();
        if (!"AGUARDANDO".equals(linha[1])) {
            return;
        }
        SessaoRef sessao = sessoes.porId((Long) linha[0]).orElseThrow();
        if (!forcado && !sessao.retomadaAtiva()) {
            atualizar(id, StatusRetomada.CANCELADA, "A retomada foi desligada para esta sessão.", null, null);
            return;
        }
        if (!forcado && !"AGUARDANDO_COTA".equals(sessao.status())) {
            atualizar(
                    id,
                    StatusRetomada.CANCELADA,
                    "A sessão voltou a trabalhar antes do horário (retomada por fora).",
                    null,
                    null);
            return;
        }
        if (processos.temProcessoVivo(sessao.id())) {
            atualizar(
                    id,
                    StatusRetomada.CANCELADA,
                    "O agente desta sessão continua aberto em outro processo; continue por lá.",
                    null,
                    null);
            return;
        }
        if (!forcado) {
            Optional<Instant> esgotada = cotas.daFonte(sessao.fonteId()).stream()
                    .filter(c -> c.resetaEm() != null
                            && c.resetaEm().isAfter(Instant.now())
                            && c.percentualUsado().doubleValue() >= 100)
                    .map(RegistroCotas.Cota::resetaEm)
                    .max(Instant::compareTo);
            if (esgotada.isPresent()) {
                jdbc.sql("UPDATE retomadas SET retomar_em = ?, updated_at = now() WHERE id = ?")
                        .params(Timestamp.from(esgotada.get().plus(Duration.ofMinutes(config.margemMinutos()))), id)
                        .update();
                return;
            }
        }
        ComandoDeRetomada modelo = comandos.get(sessao.tipoFonte());
        if (modelo == null) {
            atualizar(id, StatusRetomada.FALHOU, "Não há comando de retomada para esta ferramenta.", null, null);
            return;
        }
        if (sessao.idExterno() == null || !ID_VALIDO.matcher(sessao.idExterno()).matches()) {
            atualizar(id, StatusRetomada.FALHOU, "Id da sessão inválido para retomar.", null, null);
            return;
        }
        Path pasta = sessao.diretorio() == null ? null : Path.of(sessao.diretorio());
        if (pasta == null || !Files.isDirectory(pasta)) {
            atualizar(id, StatusRetomada.FALHOU, "A pasta da sessão não existe mais.", null, null);
            return;
        }
        List<String> argumentos = modelo.argumentos(sessao.idExterno(), config.instrucao());
        String comandoTexto = modelo.executavel() + " "
                + argumentos.stream()
                        .map(a -> a.contains(" ") ? "\"" + a + "\"" : a)
                        .collect(Collectors.joining(" "));
        jdbc.sql("UPDATE retomadas SET comando = ? WHERE id = ?")
                .params(cortar(comandoTexto, 1000), id)
                .update();
        if (!executaComandos()) {
            atualizar(id, StatusRetomada.CANCELADA, "Modo simulação: o comando não foi executado.", null, null);
            return;
        }
        Path executavel = executor.localizar(modelo.executavel()).orElse(null);
        if (executavel == null) {
            atualizar(
                    id, StatusRetomada.FALHOU, "Executável '" + modelo.executavel() + "' não encontrado.", null, null);
            return;
        }
        UUID publicId = (UUID) linha[2];
        try {
            var execucao = executor.iniciar(
                    executavel,
                    argumentos,
                    pasta,
                    publicId.toString(),
                    (codigo, saida) -> aoTerminar(id, sessao, codigo, saida));
            jdbc.sql("""
                    UPDATE retomadas SET status = 'EXECUTANDO', pid = ?, iniciada_em = now(), updated_at = now()
                    WHERE id = ?""").params(execucao.pid(), id).update();
            Map<String, Object> dados = new LinkedHashMap<>();
            dados.put("sessao", sessao.publicId().toString());
            dados.put("comando", comandoTexto);
            dados.put("diretorio", pasta.toString());
            dados.put("pid", execucao.pid());
            dados.put("forcado", forcado);
            auditor.execucao(ENTIDADE, id, dados);
            log.info("Retomando a sessão {} ({}) com pid {}", sessao.publicId(), sessao.tipoFonte(), execucao.pid());
        } catch (IOException e) {
            atualizar(id, StatusRetomada.FALHOU, "Não foi possível iniciar o comando: " + e.getMessage(), null, null);
        }
        publicador.publishEvent(new AtividadeRegistrada(sessao.publicId()));
    }

    private void aoTerminar(long id, SessaoRef sessao, int codigo, String saida) {
        transacao.executeWithoutResult(s -> {
            atualizar(id, codigo == 0 ? StatusRetomada.CONCLUIDA : StatusRetomada.FALHOU, null, codigo, saida);
            Map<String, Object> dados = new LinkedHashMap<>();
            dados.put("sessao", sessao.publicId().toString());
            dados.put("codigoSaida", codigo);
            auditor.execucao(ENTIDADE, id, dados);
            publicador.publishEvent(new AtividadeRegistrada(sessao.publicId()));
        });
    }

    private void atualizar(long id, StatusRetomada status, String motivo, Integer codigo, String saida) {
        jdbc.sql("""
                UPDATE retomadas SET status = ?, motivo = coalesce(?, motivo), codigo_saida = ?,
                    saida = coalesce(?, saida), concluida_em = now(), updated_at = now()
                WHERE id = ?""")
                .params(status.name(), cortar(motivo, 500), codigo, cortar(saida, 4000), id)
                .update();
    }

    // ---------- ações da tela ----------

    @Transactional
    public void definirAtiva(UUID sessao, boolean ativa) {
        SessaoRef ref = sessoes.obter(sessao);
        sessoes.definirRetomada(sessao, ativa);
        if (!ativa) {
            jdbc.sql("""
                    UPDATE retomadas SET status = 'CANCELADA', motivo = 'Retomada desligada pelo usuário.',
                        concluida_em = now(), updated_at = now()
                    WHERE sessao_id = ? AND status = 'AGUARDANDO'""").param(ref.id()).update();
        }
    }

    @Transactional
    public void retomarAgora(UUID sessao) {
        long id = aguardandoDe(sessao);
        executar(id, true);
    }

    @Transactional
    public void cancelar(UUID sessao) {
        long id = aguardandoDe(sessao);
        atualizar(id, StatusRetomada.CANCELADA, "Cancelada pelo usuário.", null, null);
        publicador.publishEvent(new AtividadeRegistrada(sessao));
    }

    private long aguardandoDe(UUID sessao) {
        SessaoRef ref = sessoes.obter(sessao);
        return jdbc.sql("SELECT id FROM retomadas WHERE sessao_id = ? AND status = 'AGUARDANDO'")
                .param(ref.id())
                .query(Long.class)
                .optional()
                .orElseThrow(() -> new RegraNegocioException("Esta sessão não tem retomada aguardando."));
    }

    @Transactional(readOnly = true)
    public Optional<Situacao> situacao(long sessaoId) {
        return jdbc.sql("""
                        SELECT public_id, status, motivo, retomar_em, tentativa, comando, saida, codigo_saida, concluida_em
                        FROM retomadas WHERE sessao_id = ? AND created_at >= now() - interval '24 hours'
                        ORDER BY created_at DESC LIMIT 1""")
                .param(sessaoId)
                .query((rs, n) -> {
                    int codigo = rs.getInt("codigo_saida");
                    boolean semCodigo = rs.wasNull();
                    Timestamp concluida = rs.getTimestamp("concluida_em");
                    return new Situacao(
                            rs.getObject("public_id", UUID.class),
                            StatusRetomada.valueOf(rs.getString("status")),
                            rs.getString("motivo"),
                            rs.getTimestamp("retomar_em").toInstant(),
                            rs.getInt("tentativa"),
                            rs.getString("comando"),
                            rs.getString("saida"),
                            semCodigo ? null : codigo,
                            concluida == null ? null : concluida.toInstant());
                })
                .optional();
    }

    private static String cortar(String texto, int max) {
        if (texto == null || texto.length() <= max) {
            return texto;
        }
        return texto.substring(texto.length() - max);
    }
}
