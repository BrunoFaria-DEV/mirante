package br.com.mirante.adaptadores.otel;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReceptorOtlpController {

    @PostMapping({"/api/adaptadores/otel/v1/traces", "/api/adaptadores/otel/v1/logs"})
    @PreAuthorize("hasAuthority('INGESTAO')")
    public ProblemDetail receber() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_IMPLEMENTED, "Receptor OTLP ainda não implementado");
    }
}
