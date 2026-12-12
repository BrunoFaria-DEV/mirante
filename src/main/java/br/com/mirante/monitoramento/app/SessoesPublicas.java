package br.com.mirante.monitoramento.app;

import br.com.mirante.monitoramento.domain.AtividadeRegistrada;
import br.com.mirante.monitoramento.domain.SessaoRepository;
import br.com.mirante.shared.erro.NaoEncontradoException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Serviço publicado pelo monitoramento para os outros módulos (processos, retomada, diagrama): consulta sessões
 * por id externo e grava a ligação entre ferramentas, sem expor as entidades.
 */
@Service
public class SessoesPublicas {

    /** Visão mínima de uma sessão para os outros módulos. */
    public record SessaoRef(
            long id,
            UUID publicId,
            long fonteId,
            String tipoFonte,
            String idExterno,
            String diretorio,
            String status,
            boolean retomadaAtiva,
            Long sessaoPaiId) {}

    private static final String SELECT = """
            SELECT s.id, s.public_id, s.fonte_id, f.tipo, s.id_externo, s.diretorio, s.status, s.retomada_ativa,
                   s.sessao_pai_id
            FROM sessoes s JOIN fontes f ON f.id = s.fonte_id
            """;

    private final JdbcClient jdbc;
    private final SessaoRepository sessoes;
    private final ApplicationEventPublisher publicador;

    SessoesPublicas(JdbcClient jdbc, SessaoRepository sessoes, ApplicationEventPublisher publicador) {
        this.jdbc = jdbc;
        this.sessoes = sessoes;
        this.publicador = publicador;
    }

    @Transactional(readOnly = true)
    public Optional<SessaoRef> porIdExterno(String idExterno) {
        return jdbc.sql(SELECT + " WHERE s.id_externo = ? ORDER BY s.ultima_atividade_em DESC LIMIT 1")
                .param(idExterno)
                .query(SessoesPublicas::ref)
                .optional();
    }

    @Transactional(readOnly = true)
    public Optional<SessaoRef> porId(long id) {
        return jdbc.sql(SELECT + " WHERE s.id = ?")
                .param(id)
                .query(SessoesPublicas::ref)
                .optional();
    }

    @Transactional(readOnly = true)
    public SessaoRef obter(UUID publicId) {
        return jdbc.sql(SELECT + " WHERE s.public_id = ?")
                .param(publicId)
                .query(SessoesPublicas::ref)
                .optional()
                .orElseThrow(() -> NaoEncontradoException.de("Sessão"));
    }

    /** Sessões filhas (ligadas por outra ferramenta) de uma sessão. */
    @Transactional(readOnly = true)
    public List<SessaoRef> filhas(long sessaoId) {
        return jdbc.sql(SELECT + " WHERE s.sessao_pai_id = ? ORDER BY s.iniciada_em")
                .param(sessaoId)
                .query(SessoesPublicas::ref)
                .list();
    }

    /**
     * Liga a sessão {@code filhaId} à sessão {@code paiId} (só se ainda não tiver pai). O agente pai é o que rodou
     * por último, antes do início da filha, um comando que menciona a ferramenta da filha; senão, o principal.
     */
    @Transactional
    public boolean vincular(long filhaId, long paiId, String nomeFerramentaFilha) {
        if (filhaId == paiId) {
            return false;
        }
        Instant inicio = jdbc.sql("SELECT iniciada_em FROM sessoes WHERE id = ? AND sessao_pai_id IS NULL")
                .param(filhaId)
                .query(Timestamp.class)
                .optional()
                .map(Timestamp::toInstant)
                .orElse(null);
        if (inicio == null) {
            return false;
        }
        Long agente = jdbc.sql("""
                        SELECT agente_id FROM eventos
                        WHERE sessao_id = ? AND tipo = 'FERRAMENTA_INICIO' AND ocorrido_em <= ?
                          AND lower(coalesce(resumo, '')) LIKE ?
                        ORDER BY ocorrido_em DESC LIMIT 1""")
                .params(paiId, Timestamp.from(inicio.plusSeconds(60)), "%" + nomeFerramentaFilha.toLowerCase() + "%")
                .query(Long.class)
                .optional()
                .or(() -> jdbc.sql("SELECT id FROM agentes WHERE sessao_id = ? AND id_externo = 'principal'")
                        .param(paiId)
                        .query(Long.class)
                        .optional())
                .orElse(null);
        int n = jdbc.sql("UPDATE sessoes SET sessao_pai_id = ?, agente_pai_id = ?, updated_at = now()"
                        + " WHERE id = ? AND sessao_pai_id IS NULL")
                .params(paiId, agente, filhaId)
                .update();
        if (n > 0) {
            porId(filhaId).ifPresent(s -> publicador.publishEvent(new AtividadeRegistrada(s.publicId())));
        }
        return n > 0;
    }

    @Transactional
    public void definirRetomada(UUID sessao, boolean ativa) {
        sessoes.obter(sessao).definirRetomada(ativa);
        publicador.publishEvent(new AtividadeRegistrada(sessao));
    }

    private static SessaoRef ref(java.sql.ResultSet rs, int i) throws java.sql.SQLException {
        long pai = rs.getLong("sessao_pai_id");
        return new SessaoRef(
                rs.getLong("id"),
                rs.getObject("public_id", UUID.class),
                rs.getLong("fonte_id"),
                rs.getString("tipo"),
                rs.getString("id_externo"),
                rs.getString("diretorio"),
                rs.getString("status"),
                rs.getBoolean("retomada_ativa"),
                rs.wasNull() ? null : pai);
    }
}
