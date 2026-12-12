package br.com.mirante.mapa.app;

import br.com.mirante.mapa.app.CaixaDoMapa.Alvo;
import br.com.mirante.mapa.app.CaixaDoMapa.Caixa;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Monta o diagrama: um nó por agente, ligado ao agente pai (mesma sessão) ou ao agente que abriu a sessão (outra
 * ferramenta). As sessões sem pai ligam-se ao nó da máquina. Cada ligação recebe as caixinhas que se aplicam.
 */
@Service
@Transactional(readOnly = true)
public class MontarMapa {

    private static final Logger log = LoggerFactory.getLogger(MontarMapa.class);
    public static final String MAQUINA = "maquina";

    public record No(
            String id,
            String tipo,
            UUID sessao,
            String idExterno,
            String titulo,
            String subtitulo,
            String ferramenta,
            String status,
            String atividade,
            String modelo,
            long tokens,
            Instant ultimaAtividade) {}

    public record Ligacao(String de, String para, List<Caixa> caixas) {}

    public record Mapa(List<No> nos, List<Ligacao> ligacoes) {}

    private record Linha(Alvo alvo, String paiInterno, String paiSessao, No no) {}

    private final JdbcClient jdbc;
    private final List<CaixaDoMapa> caixas;

    MontarMapa(JdbcClient jdbc, List<CaixaDoMapa> caixas) {
        this.jdbc = jdbc;
        this.caixas = caixas.stream()
                .sorted(Comparator.comparingInt(CaixaDoMapa::ordem).thenComparing(CaixaDoMapa::tipo))
                .toList();
    }

    /** Sessões vivas (ou com atividade nas últimas horas) e as sessões ligadas a elas. */
    public Mapa daMaquina(Duration janela) {
        List<Long> ids = jdbc.sql("""
                        WITH RECURSIVE base AS (
                            SELECT id, sessao_pai_id FROM sessoes
                            WHERE NOT arquivada AND (status IN ('ATIVA', 'AGUARDANDO', 'AGUARDANDO_COTA', 'OCIOSA')
                                  OR ultima_atividade_em >= ?)
                        ), acima AS (
                            SELECT id, sessao_pai_id FROM base
                            UNION SELECT s.id, s.sessao_pai_id FROM sessoes s JOIN acima a ON s.id = a.sessao_pai_id
                        )
                        SELECT id FROM acima""")
                .param(Timestamp.from(Instant.now().minus(janela)))
                .query(Long.class)
                .list();
        return montar(ids);
    }

    /** Árvore inteira (de cima a baixo) em que a sessão está. */
    public Mapa daSessao(UUID sessao) {
        List<Long> ids = jdbc.sql("""
                        WITH RECURSIVE acima AS (
                            SELECT id, sessao_pai_id FROM sessoes WHERE public_id = ?
                            UNION SELECT s.id, s.sessao_pai_id FROM sessoes s JOIN acima a ON s.id = a.sessao_pai_id
                        ), raiz AS (SELECT id FROM acima WHERE sessao_pai_id IS NULL),
                        abaixo AS (
                            SELECT id FROM raiz
                            UNION SELECT s.id FROM sessoes s JOIN abaixo b ON s.sessao_pai_id = b.id
                        )
                        SELECT id FROM abaixo""").param(sessao).query(Long.class).list();
        return montar(ids);
    }

    private Mapa montar(List<Long> sessoes) {
        List<No> nos = new ArrayList<>();
        List<Ligacao> ligacoes = new ArrayList<>();
        nos.add(new No(MAQUINA, "MAQUINA", null, null, "Esta máquina", null, null, null, null, null, 0, null));
        if (sessoes.isEmpty()) {
            return new Mapa(nos, ligacoes);
        }
        List<Linha> linhas =
                jdbc.sql("""
                        SELECT a.id AS agente_id, a.public_id AS agente, a.tipo AS tipo_agente, a.id_externo AS agente_externo, a.nome, a.tarefa,
                               coalesce(a.modelo, s.modelo) AS modelo, a.status, a.atividade_atual,
                               a.tokens_entrada + a.tokens_saida AS tokens, a.ultima_atividade_em,
                               pa.public_id AS agente_pai,
                               s.id AS sessao_id, s.public_id AS sessao, s.id_externo, s.titulo, s.diretorio,
                               s.status AS status_sessao, s.retomada_ativa, f.tipo AS tipo_fonte, f.nome AS fonte,
                               sp.public_id AS agente_pai_sessao
                        FROM agentes a
                        JOIN sessoes s ON s.id = a.sessao_id
                        JOIN fontes f ON f.id = s.fonte_id
                        LEFT JOIN agentes pa ON pa.id = a.agente_pai_id
                        LEFT JOIN agentes sp ON sp.id = s.agente_pai_id AND a.tipo = 'PRINCIPAL'
                        WHERE a.sessao_id IN (:ids)
                        ORDER BY s.iniciada_em, a.iniciado_em""").param("ids", sessoes).query(MontarMapa::linha).list();
        Map<String, Boolean> existentes = new HashMap<>();
        linhas.forEach(l -> existentes.put(l.no().id(), true));
        for (Linha l : linhas) {
            nos.add(l.no());
            String pai = l.paiInterno() != null && existentes.containsKey(l.paiInterno())
                    ? l.paiInterno()
                    : l.paiSessao() != null && existentes.containsKey(l.paiSessao()) ? l.paiSessao() : null;
            if (pai == null && !l.alvo().principal()) {
                // Subagente cujo pai não chegou: pendura no principal da sessão.
                pai = linhas.stream()
                        .filter(o -> o.alvo().sessaoId() == l.alvo().sessaoId()
                                && o.alvo().principal())
                        .map(o -> o.no().id())
                        .findFirst()
                        .orElse(null);
            }
            ligacoes.add(new Ligacao(pai == null ? MAQUINA : pai, l.no().id(), caixasPara(l.alvo())));
        }
        return new Mapa(nos, ligacoes);
    }

    private List<Caixa> caixasPara(Alvo alvo) {
        List<Caixa> lista = new ArrayList<>();
        for (CaixaDoMapa caixa : caixas) {
            try {
                caixa.montar(alvo).ifPresent(lista::add);
            } catch (RuntimeException e) {
                // Uma caixinha com problema não derruba o mapa.
                log.warn("Caixinha '{}' falhou para o agente {}", caixa.tipo(), alvo.agente(), e);
            }
        }
        return lista;
    }

    private static Linha linha(ResultSet rs, int n) throws SQLException {
        boolean principal = "PRINCIPAL".equals(rs.getString("tipo_agente"));
        UUID agente = rs.getObject("agente", UUID.class);
        UUID sessao = rs.getObject("sessao", UUID.class);
        String diretorio = rs.getString("diretorio");
        String titulo = principal
                ? Optional.ofNullable(rs.getString("titulo"))
                        .filter(t -> !t.isBlank())
                        .orElse(pasta(diretorio))
                : Optional.ofNullable(rs.getString("nome")).orElse("Subagente");
        String subtitulo = principal ? rs.getString("fonte") : rs.getString("tarefa");
        Alvo alvo = new Alvo(
                rs.getLong("sessao_id"),
                sessao,
                rs.getString("tipo_fonte"),
                rs.getString("id_externo"),
                diretorio,
                rs.getString("status_sessao"),
                rs.getBoolean("retomada_ativa"),
                rs.getLong("agente_id"),
                agente,
                principal);
        No no = new No(
                agente.toString(),
                principal ? "PRINCIPAL" : "SUBAGENTE",
                sessao,
                principal ? rs.getString("id_externo") : rs.getString("agente_externo"),
                titulo,
                subtitulo,
                rs.getString("tipo_fonte"),
                rs.getString("status"),
                rs.getString("atividade_atual"),
                rs.getString("modelo"),
                rs.getLong("tokens"),
                rs.getTimestamp("ultima_atividade_em").toInstant());
        UUID paiInterno = rs.getObject("agente_pai", UUID.class);
        UUID paiSessao = rs.getObject("agente_pai_sessao", UUID.class);
        return new Linha(
                alvo,
                paiInterno == null ? null : paiInterno.toString(),
                paiSessao == null ? null : paiSessao.toString(),
                no);
    }

    private static String pasta(String diretorio) {
        if (diretorio == null || diretorio.isBlank()) {
            return "Sessão";
        }
        String d = diretorio.endsWith("/") ? diretorio.substring(0, diretorio.length() - 1) : diretorio;
        return d.substring(d.lastIndexOf('/') + 1);
    }
}
