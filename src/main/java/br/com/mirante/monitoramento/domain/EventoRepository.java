package br.com.mirante.monitoramento.domain;

import br.com.mirante.ingestao.domain.TipoEvento;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.ObjectMapper;

/**
 * Gravação dos eventos em SQL puro: {@code ON CONFLICT} garante a deduplicação entre fontes que contam o mesmo
 * fato (ex.: hook e transcrição do Claude Code). A leitura para as telas fica em {@code ConsultaEventos}.
 */
@Repository
public class EventoRepository {

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    EventoRepository(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    /**
     * Insere o evento. Se a chave já existe e o novo evento é de subagente, corrige o agente (o hook pode ter
     * atribuído ao principal uma ferramenta que a transcrição mostra ser de um subagente).
     *
     * @return {@code true} se o evento é novo
     */
    public boolean inserir(
            long sessaoId,
            long agenteId,
            boolean deSubagente,
            TipoEvento tipo,
            String ferramenta,
            String resumo,
            Map<String, Object> dados,
            Instant ocorridoEm,
            String chave) {
        return jdbc.sql("""
                INSERT INTO eventos (sessao_id, agente_id, tipo, ferramenta, resumo, dados, ocorrido_em, chave_dedup)
                VALUES (?, ?, ?, ?, ?, ?::jsonb, ?, ?)
                ON CONFLICT (sessao_id, chave_dedup) DO UPDATE SET agente_id = EXCLUDED.agente_id
                    WHERE ? AND eventos.agente_id <> EXCLUDED.agente_id
                RETURNING (xmax = 0) AS inserido""")
                .params(
                        sessaoId,
                        agenteId,
                        tipo.name(),
                        ferramenta,
                        resumo,
                        json.writeValueAsString(dados == null ? Map.of() : dados),
                        Timestamp.from(ocorridoEm),
                        chave,
                        deSubagente)
                .query(Boolean.class)
                .optional()
                .orElse(false);
    }

    /** Agente que fez a chamada de ferramenta {@code idChamada} (usado para achar o pai de um subagente). */
    public Optional<Long> agenteDaChamada(long sessaoId, String idChamada) {
        return jdbc.sql("SELECT agente_id FROM eventos WHERE sessao_id = ? AND chave_dedup = ?")
                .params(sessaoId, "ferramenta:" + idChamada + ":inicio")
                .query(Long.class)
                .optional();
    }

    public int apagarAntesDe(Instant limite) {
        return jdbc.sql("DELETE FROM eventos WHERE ocorrido_em < ?")
                .params(Timestamp.from(limite))
                .update();
    }
}
