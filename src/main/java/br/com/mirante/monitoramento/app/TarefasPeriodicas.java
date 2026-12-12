package br.com.mirante.monitoramento.app;

import br.com.mirante.monitoramento.domain.AtividadeRegistrada;
import br.com.mirante.monitoramento.domain.EventoRepository;
import br.com.mirante.monitoramento.domain.SessaoRepository;
import br.com.mirante.monitoramento.domain.StatusSessao;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Marca sessões paradas como inativas (a cada minuto) e apaga eventos antigos (todo dia às 3h). */
@Component
class TarefasPeriodicas {

    private static final Logger log = LoggerFactory.getLogger(TarefasPeriodicas.class);
    static final EnumSet<StatusSessao> VIVAS =
            EnumSet.of(StatusSessao.ATIVA, StatusSessao.AGUARDANDO, StatusSessao.OCIOSA);
    /** Aparecem no painel mesmo sem atividade recente (aguardando cota não vira inativa). */
    static final EnumSet<StatusSessao> NO_PAINEL =
            EnumSet.of(StatusSessao.ATIVA, StatusSessao.AGUARDANDO, StatusSessao.OCIOSA, StatusSessao.AGUARDANDO_COTA);

    private final SessaoRepository sessoes;
    private final EventoRepository eventos;
    private final ApplicationEventPublisher publicador;
    private final Duration paraInativa;
    private final Duration retencao;

    TarefasPeriodicas(
            SessaoRepository sessoes,
            EventoRepository eventos,
            ApplicationEventPublisher publicador,
            @Value("${mirante.monitoramento.minutos-para-inativa:15}") long minutosParaInativa,
            @Value("${mirante.monitoramento.dias-de-retencao:90}") long diasDeRetencao) {
        this.sessoes = sessoes;
        this.eventos = eventos;
        this.publicador = publicador;
        this.paraInativa = Duration.ofMinutes(minutosParaInativa);
        this.retencao = Duration.ofDays(diasDeRetencao);
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    @Transactional
    public void marcarInativas() {
        Instant agora = Instant.now();
        int n = sessoes.marcarInativas(agora.minus(paraInativa), VIVAS, agora);
        if (n > 0) {
            log.debug("{} sessão(ões) marcadas como inativas", n);
            sessoes.inativadasDesde(agora).forEach(id -> publicador.publishEvent(new AtividadeRegistrada(id)));
        }
    }

    @Scheduled(cron = "0 0 3 * * *")
    @Transactional
    public void apagarAntigos() {
        int n = eventos.apagarAntesDe(Instant.now().minus(retencao));
        log.info("Retenção: {} evento(s) com mais de {} dias apagados", n, retencao.toDays());
    }
}
