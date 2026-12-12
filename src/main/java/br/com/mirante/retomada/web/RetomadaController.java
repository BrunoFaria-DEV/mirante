package br.com.mirante.retomada.web;

import br.com.mirante.retomada.app.SentinelaRetomada;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Ações da caixinha de retomada (chamadas por fetch, com CSRF). */
@RestController
@RequestMapping("/sessoes/{id}/retomada")
@PreAuthorize("hasAuthority('RETOMADA_GERENCIAR')")
class RetomadaController {

    private final SentinelaRetomada sentinela;

    RetomadaController(SentinelaRetomada sentinela) {
        this.sentinela = sentinela;
    }

    @PostMapping("/ativa")
    ResponseEntity<Void> ativa(@PathVariable UUID id, @RequestParam boolean ativa) {
        sentinela.definirAtiva(id, ativa);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/agora")
    ResponseEntity<Void> agora(@PathVariable UUID id) {
        sentinela.retomarAgora(id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/cancelar")
    ResponseEntity<Void> cancelar(@PathVariable UUID id) {
        sentinela.cancelar(id);
        return ResponseEntity.noContent().build();
    }
}
