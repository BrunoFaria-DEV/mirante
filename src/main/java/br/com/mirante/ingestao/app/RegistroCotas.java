package br.com.mirante.ingestao.app;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Limites de uso informados pelas ferramentas (ex.: "Limite de 5 horas", "Semanal"). Os adaptadores registram; as
 * telas e a retomada consultam. Uma leitura mais antiga que a gravada é ignorada.
 */
@Service
public class RegistroCotas {

    /** Um limite de uso de uma fonte, como a ferramenta informou por último. */
    public record Cota(
            long fonteId,
            String fonte,
            String tipoFonte,
            String limite,
            String rotulo,
            Integer janelaMinutos,
            BigDecimal percentualUsado,
            Instant resetaEm,
            Instant atualizadoEm) {}

    private final JdbcClient jdbc;

    RegistroCotas(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void registrar(
            long fonteId,
            String limite,
            String rotulo,
            Integer janelaMinutos,
            double percentualUsado,
            Instant resetaEm,
            Instant atualizadoEm) {
        BigDecimal percentual =
                BigDecimal.valueOf(Math.max(0, Math.min(100, percentualUsado))).setScale(2, RoundingMode.HALF_UP);
        jdbc.sql("""
                INSERT INTO cotas (fonte_id, limite, rotulo, janela_minutos, percentual_usado, reseta_em, atualizado_em)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                ON CONFLICT (fonte_id, limite) DO UPDATE SET rotulo = EXCLUDED.rotulo,
                    janela_minutos = EXCLUDED.janela_minutos, percentual_usado = EXCLUDED.percentual_usado,
                    reseta_em = EXCLUDED.reseta_em, atualizado_em = EXCLUDED.atualizado_em, updated_at = now()
                WHERE cotas.atualizado_em <= EXCLUDED.atualizado_em""")
                .params(
                        fonteId,
                        limite,
                        rotulo,
                        janelaMinutos,
                        percentual,
                        resetaEm == null ? null : Timestamp.from(resetaEm),
                        Timestamp.from(atualizadoEm))
                .update();
    }

    @Transactional(readOnly = true)
    public List<Cota> todas() {
        return jdbc.sql(SELECT + " ORDER BY f.nome, c.janela_minutos NULLS LAST, c.limite")
                .query(RegistroCotas::cota)
                .list();
    }

    @Transactional(readOnly = true)
    public List<Cota> daFonte(long fonteId) {
        return jdbc.sql(SELECT + " WHERE c.fonte_id = ? ORDER BY c.janela_minutos NULLS LAST, c.limite")
                .param(fonteId)
                .query(RegistroCotas::cota)
                .list();
    }

    private static final String SELECT = """
            SELECT c.fonte_id, f.nome, f.tipo, c.limite, c.rotulo, c.janela_minutos, c.percentual_usado, c.reseta_em,
                   c.atualizado_em
            FROM cotas c JOIN fontes f ON f.id = c.fonte_id""";

    private static Cota cota(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        Timestamp reset = rs.getTimestamp("reseta_em");
        int janela = rs.getInt("janela_minutos");
        boolean semJanela = rs.wasNull();
        return new Cota(
                rs.getLong("fonte_id"),
                rs.getString("nome"),
                rs.getString("tipo"),
                rs.getString("limite"),
                rs.getString("rotulo"),
                semJanela ? null : janela,
                rs.getBigDecimal("percentual_usado"),
                reset == null ? null : reset.toInstant(),
                rs.getTimestamp("atualizado_em").toInstant());
    }

    /** Rótulo legível para uma janela de limite: 300 → "Limite de 5 horas", 10080 → "Semanal". */
    public static String rotuloJanela(Integer minutos) {
        if (minutos == null || minutos <= 0) {
            return "Limite de uso";
        }
        if (minutos == 10080) {
            return "Semanal";
        }
        if (minutos % 1440 == 0) {
            return minutos == 1440 ? "Diário" : "Limite de " + (minutos / 1440) + " dias";
        }
        if (minutos % 60 == 0) {
            return "Limite de " + (minutos / 60) + (minutos == 60 ? " hora" : " horas");
        }
        return "Limite de " + minutos + " min";
    }
}
