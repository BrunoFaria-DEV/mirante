package br.com.mirante.monitoramento.web;

import br.com.mirante.monitoramento.domain.AtividadeRegistrada;
import br.com.mirante.shared.tempo.CanalTempoReal;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Component
class NotificarAtividade {
    private final CanalTempoReal canal;

    NotificarAtividade(CanalTempoReal canal) {
        this.canal = canal;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT, fallbackExecution = true)
    void notificar(AtividadeRegistrada atividade) {
        canal.publicar("painel", "atividade", atividade);
        canal.publicar("sessao:" + atividade.sessao(), "atividade", atividade);
    }
}
