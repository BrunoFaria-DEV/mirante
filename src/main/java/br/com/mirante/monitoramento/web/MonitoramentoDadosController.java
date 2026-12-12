package br.com.mirante.monitoramento.web;

import br.com.mirante.monitoramento.app.ConsultaMonitoramento;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MonitoramentoDadosController {
    private final ConsultaMonitoramento consulta;

    MonitoramentoDadosController(ConsultaMonitoramento consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/painel/dados")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    PainelDados painel() {
        return PainelDados.de(consulta.painel());
    }

    @GetMapping("/sessoes/{id}/dados")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    SessaoDados sessao(
            @PathVariable UUID id,
            @RequestParam(required = false) UUID agente,
            @RequestParam(required = false) Long antes) {
        return SessaoDados.de(consulta.linhaDoTempo(id, agente, antes));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail acessoNegado() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, "Você não tem permissão para ver sessões.");
    }
}
