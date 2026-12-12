package br.com.mirante.monitoramento.app;

import br.com.mirante.monitoramento.domain.AtividadeRegistrada;
import br.com.mirante.shared.erro.NaoEncontradoException;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ArquivarSessao {
    private final JdbcClient jdbc;
    private final ApplicationEventPublisher eventos;

    public ArquivarSessao(JdbcClient jdbc, ApplicationEventPublisher eventos) {
        this.jdbc = jdbc;
        this.eventos = eventos;
    }

    @Transactional
    public void executar(UUID id, boolean arquivada) {
        int alteradas = jdbc.sql("UPDATE sessoes SET arquivada = ?, updated_at = now()"
                        + " WHERE public_id = ? AND arquivada <> ?")
                .params(arquivada, id, arquivada)
                .update();
        if (alteradas > 0) {
            eventos.publishEvent(new AtividadeRegistrada(id));
        } else if (jdbc.sql("SELECT 1 FROM sessoes WHERE public_id = ?")
                .param(id)
                .query(Integer.class)
                .optional()
                .isEmpty()) {
            throw NaoEncontradoException.de("Sessão");
        }
    }
}
