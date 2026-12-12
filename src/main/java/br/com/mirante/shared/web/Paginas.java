package br.com.mirante.shared.web;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

/** Paginação padrão das listagens (página começa em 0 na URL: {@code ?pagina=0}). */
public final class Paginas {

    public static final int TAMANHO = 30;

    private Paginas() {}

    public static Pageable de(Integer pagina, Sort ordem) {
        return PageRequest.of(pagina == null || pagina < 0 ? 0 : pagina, TAMANHO, ordem);
    }
}
