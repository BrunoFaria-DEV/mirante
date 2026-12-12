package br.com.mirante.monitoramento.web;

import br.com.mirante.monitoramento.app.ConsultaMonitoramento;
import br.com.mirante.shared.tempo.CanalTempoReal;
import java.util.UUID;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@Controller
class MonitoramentoStreamController {
    private final ConsultaMonitoramento consulta;
    private final CanalTempoReal canal;

    MonitoramentoStreamController(ConsultaMonitoramento consulta, CanalTempoReal canal) {
        this.consulta = consulta;
        this.canal = canal;
    }

    @GetMapping(value = "/painel/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    SseEmitter painel() {
        return canal.inscrever("painel");
    }

    @GetMapping(value = "/sessoes/{id}/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    SseEmitter sessao(@PathVariable UUID id) {
        consulta.verificarSessao(id);
        return canal.inscrever("sessao:" + id);
    }
}
