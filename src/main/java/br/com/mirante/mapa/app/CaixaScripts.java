package br.com.mirante.mapa.app;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Caixinha "Scripts": os últimos comandos de terminal que o agente rodou, com o resultado. */
@Component
class CaixaScripts implements CaixaDoMapa {

    record Script(String comando, String resultado, boolean erro, boolean rodando, Instant quando) {}

    record Dados(List<Script> scripts, long total) {}

    private static final int LIMITE = 6;
    private final JdbcClient jdbc;

    CaixaScripts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public String tipo() {
        return "scripts";
    }

    @Override
    public int ordem() {
        return 20;
    }

    @Override
    public Optional<Caixa> montar(Alvo alvo) {
        // Cada início é pareado com o seu fim pela chave (ferramenta:<id>:inicio|fim).
        List<Script> scripts = jdbc.sql("""
                        SELECT i.resumo, f.resumo AS fim, coalesce((f.dados->>'erro')::boolean, false) AS erro,
                               f.id IS NULL AS rodando, i.ocorrido_em
                        FROM eventos i
                        LEFT JOIN eventos f ON f.sessao_id = i.sessao_id
                             AND f.chave_dedup = replace(i.chave_dedup, ':inicio', ':fim')
                        WHERE i.agente_id = ? AND i.tipo = 'FERRAMENTA_INICIO'
                          AND i.ferramenta IN ('Bash', 'shell', 'PowerShell')
                        ORDER BY i.ocorrido_em DESC LIMIT ?""")
                .params(alvo.agenteId(), LIMITE)
                .query((rs, n) -> new Script(
                        rs.getString("resumo"),
                        rs.getString("fim"),
                        rs.getBoolean("erro"),
                        rs.getBoolean("rodando"),
                        rs.getTimestamp("ocorrido_em").toInstant()))
                .list();
        if (scripts.isEmpty()) {
            return Optional.empty();
        }
        long total = jdbc.sql("""
                        SELECT count(*) FROM eventos WHERE agente_id = ? AND tipo = 'FERRAMENTA_INICIO'
                          AND ferramenta IN ('Bash', 'shell', 'PowerShell')""").param(alvo.agenteId()).query(Long.class).single();
        return Optional.of(new Caixa(tipo(), "Scripts", "terminal", new Dados(scripts, total)));
    }
}
