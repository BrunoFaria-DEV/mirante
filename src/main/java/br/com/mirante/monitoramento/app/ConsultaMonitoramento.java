package br.com.mirante.monitoramento.app;

import br.com.mirante.ingestao.app.CatalogoFontes;
import br.com.mirante.monitoramento.domain.Agente;
import br.com.mirante.monitoramento.domain.AgenteRepository;
import br.com.mirante.monitoramento.domain.Frente;
import br.com.mirante.monitoramento.domain.FrenteRepository;
import br.com.mirante.monitoramento.domain.Sessao;
import br.com.mirante.monitoramento.domain.SessaoRepository;
import br.com.mirante.monitoramento.domain.StatusSessao;
import br.com.mirante.monitoramento.domain.TipoAgente;
import br.com.mirante.shared.erro.NaoEncontradoException;
import br.com.mirante.shared.web.Fmt;
import jakarta.persistence.EntityManager;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ConsultaMonitoramento {
    private static final int LIMITE_EVENTOS = 200;

    public record Painel(
            List<Frente> frentes, List<Sessao> sessoes, Map<Long, List<Agente>> agentes, Map<Long, String> fontes) {}

    public record Detalhe(Sessao sessao, String fonte) {}

    public record Linha(
            long id, UUID sessao, UUID agente, String tipo, String ferramenta, String resumo, Instant ocorridoEm) {}

    public record LinhaDoTempo(Detalhe detalhe, List<Agente> agentes, List<Linha> eventos, Long antes, String fuso) {}

    private final SessaoRepository sessoes;
    private final FrenteRepository frentes;
    private final AgenteRepository agentes;
    private final CatalogoFontes fontes;
    private final JdbcClient jdbc;
    private final EntityManager entidades;
    private final Fmt.Fuso fuso;

    public ConsultaMonitoramento(
            SessaoRepository sessoes,
            FrenteRepository frentes,
            AgenteRepository agentes,
            CatalogoFontes fontes,
            JdbcClient jdbc,
            EntityManager entidades,
            Fmt.Fuso fuso) {
        this.sessoes = sessoes;
        this.frentes = frentes;
        this.agentes = agentes;
        this.fontes = fontes;
        this.jdbc = jdbc;
        this.entidades = entidades;
        this.fuso = fuso;
    }

    public Painel painel() {
        var recentes = sessoes.doPainel(Instant.now().minus(Duration.ofHours(24)), TarefasPeriodicas.NO_PAINEL);
        var ids = recentes.stream().map(Sessao::getId).toList();
        var porSessao = ids.isEmpty()
                ? Map.<Long, List<Agente>>of()
                : agentes.dasSessoes(ids).stream()
                        .filter(a -> a.getTipo() == TipoAgente.PRINCIPAL || a.getEncerradoEm() == null)
                        .collect(Collectors.groupingBy(a -> a.getSessao().getId()));
        return new Painel(frentes(), recentes, porSessao, fontes.nomes());
    }

    public List<Frente> frentes() {
        return frentes.findAllByOrderByOrdemAscNomeAsc();
    }

    public Page<Detalhe> sessoes(
            UUID frente,
            UUID fonte,
            StatusSessao status,
            LocalDate de,
            LocalDate ate,
            boolean incluirArquivadas,
            String q,
            Pageable pagina) {
        var opcoes = fontes.opcoes();
        Long fonteId = fonte == null
                ? null
                : opcoes.stream()
                        .filter(opcao -> opcao.publicId().equals(fonte))
                        .findFirst()
                        .orElseThrow(() -> NaoEncontradoException.de("Fonte"))
                        .id();
        var nomes = opcoes.stream().collect(Collectors.toMap(CatalogoFontes.Opcao::id, CatalogoFontes.Opcao::nome));
        // Os parâmetros presentes são tipados pelas comparações com as colunas.
        StringBuilder filtros = new StringBuilder(" where 1=1");
        Map<String, Object> valores = new LinkedHashMap<>();
        filtrar(filtros, valores, "f.publicId = :frente", "frente", frente);
        filtrar(filtros, valores, "s.fonteId = :fonte", "fonte", fonteId);
        filtrar(filtros, valores, "s.status = :status", "status", status);
        filtrar(filtros, valores, "s.ultimaAtividadeEm >= :de", "de", inicio(de));
        filtrar(filtros, valores, "s.ultimaAtividadeEm < :ate", "ate", fim(ate));
        if (!incluirArquivadas) {
            filtros.append(" and s.arquivada = false");
        }
        String busca = termo(q);
        filtrar(
                filtros,
                valores,
                "(lower(s.titulo) like :termo or lower(s.diretorio) like :termo)",
                "termo",
                busca == null ? null : "%" + busca.toLowerCase(Locale.ROOT) + "%");

        var dados = entidades.createQuery(
                "select s from Sessao s left join fetch s.frente f" + filtros
                        + " order by s.ultimaAtividadeEm desc, s.id desc",
                Sessao.class);
        var contagem =
                entidades.createQuery("select count(s) from Sessao s left join s.frente f" + filtros, Long.class);
        valores.forEach(dados::setParameter);
        valores.forEach(contagem::setParameter);
        long total = contagem.getSingleResult();
        if (pagina.getOffset() >= total) {
            return new PageImpl<>(List.of(), pagina, total);
        }
        var resultados = dados
                .setFirstResult(Math.toIntExact(pagina.getOffset()))
                .setMaxResults(pagina.getPageSize())
                .getResultList()
                .stream()
                .map(s -> new Detalhe(s, nomes.get(s.getFonteId())))
                .toList();
        return new PageImpl<>(resultados, pagina, total);
    }

    private static void filtrar(
            StringBuilder filtros, Map<String, Object> valores, String condicao, String nome, Object valor) {
        if (valor != null) {
            filtros.append(" and ").append(condicao);
            valores.put(nome, valor);
        }
    }

    public Detalhe detalhe(UUID id) {
        var sessao = sessoes.obter(id);
        return new Detalhe(sessao, fontes.nomes().get(sessao.getFonteId()));
    }

    public void verificarSessao(UUID id) {
        sessoes.obter(id);
    }

    public LinhaDoTempo linhaDoTempo(UUID id, UUID agente, Long antes) {
        var detalhe = detalhe(id);
        var sessaoId = detalhe.sessao().getId();
        var arvore = agentes.daSessao(sessaoId);
        var filtro = new FiltroSql();
        filtro.adicionar("e.sessao_id = ?", sessaoId);
        filtro.sePresente("a.public_id = ?", agente);
        if (antes != null) {
            filtro.adicionar("""
                    (e.ocorrido_em, e.id) < (SELECT c.ocorrido_em, c.id FROM eventos c
                                            WHERE c.id = ? AND c.sessao_id = ?)
                    """, antes, sessaoId);
        }
        var eventos = linhas(filtro, LIMITE_EVENTOS + 1, 0);
        boolean temMais = eventos.size() > LIMITE_EVENTOS;
        var pagina = temMais ? eventos.subList(0, LIMITE_EVENTOS) : eventos;
        return new LinhaDoTempo(
                detalhe,
                arvore,
                pagina,
                temMais ? pagina.getLast().id() : null,
                fuso.zona().getId());
    }

    public Page<Linha> historico(
            String q, String ferramenta, String tipo, UUID frente, LocalDate de, LocalDate ate, Pageable pagina) {
        var filtro = new FiltroSql();
        filtro.sePresente("strpos(lower(e.resumo), lower(?)) > 0", termo(q));
        filtro.sePresente("lower(e.ferramenta) = lower(?)", termo(ferramenta));
        filtro.sePresente("e.tipo = ?", termo(tipo));
        if (frente != null) {
            filtro.adicionar("s.frente_id = (SELECT id FROM frentes WHERE public_id = ?)", frente);
        }
        if (de != null) {
            filtro.adicionar("e.ocorrido_em >= ?", Timestamp.from(inicio(de)));
        }
        if (ate != null) {
            filtro.adicionar("e.ocorrido_em < ?", Timestamp.from(fim(ate)));
        }
        long total = jdbc.sql("SELECT count(*)" + filtro.from())
                .params(filtro.parametros)
                .query(Long.class)
                .single();
        return new PageImpl<>(linhas(filtro, pagina.getPageSize(), pagina.getOffset()), pagina, total);
    }

    private List<Linha> linhas(FiltroSql filtro, int limite, long offset) {
        var parametros = new ArrayList<>(filtro.parametros);
        parametros.add(limite);
        parametros.add(offset);
        return jdbc.sql("""
                SELECT e.id, s.public_id AS sessao, a.public_id AS agente, e.tipo, e.ferramenta,
                       e.resumo, e.ocorrido_em
                """ + filtro.from() + " ORDER BY e.ocorrido_em DESC, e.id DESC LIMIT ? OFFSET ?")
                .params(parametros)
                .query((rs, i) -> new Linha(
                        rs.getLong("id"),
                        rs.getObject("sessao", UUID.class),
                        rs.getObject("agente", UUID.class),
                        rs.getString("tipo"),
                        rs.getString("ferramenta"),
                        rs.getString("resumo"),
                        rs.getTimestamp("ocorrido_em").toInstant()))
                .list();
    }

    private Instant inicio(LocalDate data) {
        return data == null ? null : data.atStartOfDay(fuso.zona()).toInstant();
    }

    private Instant fim(LocalDate data) {
        return data == null ? null : inicio(data.plusDays(1));
    }

    private static String termo(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }

    private static final class FiltroSql {
        private final List<String> condicoes = new ArrayList<>();
        private final List<Object> parametros = new ArrayList<>();

        void adicionar(String condicao, Object... valores) {
            condicoes.add(condicao);
            Collections.addAll(parametros, valores);
        }

        void sePresente(String condicao, Object valor) {
            if (valor != null) {
                adicionar(condicao, valor);
            }
        }

        String from() {
            return " FROM eventos e JOIN sessoes s ON s.id = e.sessao_id JOIN agentes a ON a.id = e.agente_id"
                    + (condicoes.isEmpty() ? "" : " WHERE " + String.join(" AND ", condicoes));
        }
    }
}
