package br.com.mirante.shared.web;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

/** Monta o link de outra página mantendo os filtros: {@code ${@paginacao.url(2)}}. */
@Component("paginacao")
public class Paginacao {

    public String url(int pagina) {
        return ServletUriComponentsBuilder.fromCurrentRequest()
                .replaceQueryParam("pagina", Math.max(0, pagina))
                .build()
                .toUriString()
                .replaceFirst("^https?://[^/]+", "");
    }
}
