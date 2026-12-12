package br.com.mirante.ingestao.api;

import br.com.mirante.ingestao.app.FonteAutenticada;
import br.com.mirante.ingestao.app.Ingestao;
import br.com.mirante.ingestao.domain.EventoNormalizado;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Endpoint genérico: qualquer ferramenta pode enviar eventos já no formato normalizado (versão 1).
 * {@code POST /api/ingestao/eventos} com {@code {"eventos": [ ... ]}}; responde 202.
 */
@RestController
@Validated
class IngestaoController {

    record Lote(@NotEmpty @Size(max = 1000) List<@Valid EventoNormalizado> eventos) {}

    private final Ingestao ingestao;

    IngestaoController(Ingestao ingestao) {
        this.ingestao = ingestao;
    }

    @PostMapping("/api/ingestao/eventos")
    @ResponseStatus(HttpStatus.ACCEPTED)
    Ingestao.Resultado receber(@AuthenticationPrincipal FonteAutenticada fonte, @Valid @RequestBody Lote lote) {
        return ingestao.receber(fonte.id(), lote.eventos());
    }
}
