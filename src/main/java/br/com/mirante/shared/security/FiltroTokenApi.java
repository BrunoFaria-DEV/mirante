package br.com.mirante.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Lê o {@code Authorization: Bearer} das rotas {@code /api/**}. Sem token válido, a cadeia responde 401. */
class FiltroTokenApi extends OncePerRequestFilter {

    private static final String PREFIXO = "Bearer ";

    private final AutenticacaoPorToken autenticacao;

    FiltroTokenApi(AutenticacaoPorToken autenticacao) {
        this.autenticacao = autenticacao;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String cabecalho = req.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecalho != null && cabecalho.startsWith(PREFIXO)) {
            autenticacao
                    .autenticar(cabecalho.substring(PREFIXO.length()).trim())
                    .ifPresent(a -> {
                        // Contexto novo: não altera o objeto compartilhado de outra autenticação.
                        var contexto = SecurityContextHolder.createEmptyContext();
                        contexto.setAuthentication(a);
                        SecurityContextHolder.setContext(contexto);
                    });
        }
        chain.doFilter(req, res);
    }
}
