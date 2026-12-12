package br.com.mirante.adaptadores.claudecode;

import br.com.mirante.ingestao.app.FonteAutenticada;
import br.com.mirante.ingestao.app.Ingestao;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
class HooksClaudeCodeController {

    private final Ingestao ingestao;

    HooksClaudeCodeController(Ingestao ingestao) {
        this.ingestao = ingestao;
    }

    @PostMapping("/api/adaptadores/claude-code/hooks")
    @PreAuthorize("hasAuthority('INGESTAO')")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public void receber(@AuthenticationPrincipal FonteAutenticada fonte, @RequestBody JsonNode payload) {
        ingestao.receber(fonte.id(), MapeadorHooks.mapear(payload, Instant.now()));
    }
}
