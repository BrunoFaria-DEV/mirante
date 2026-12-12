package br.com.mirante.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Enquanto não houver usuário, manda toda tela para {@code /primeiro-acesso} (cria o administrador). */
class FiltroPrimeiroAcesso extends OncePerRequestFilter {

    static final String ROTA = "/primeiro-acesso";

    private final EstadoInstalacao estado;
    private volatile boolean configurada;

    FiltroPrimeiroAcesso(EstadoInstalacao estado) {
        this.estado = estado;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if (!configurada) {
            configurada = estado.configurada();
        }
        String uri = req.getRequestURI();
        boolean livre = uri.startsWith("/dist/") || uri.startsWith("/error") || uri.equals("/favicon.svg");
        if (!configurada && !livre && !uri.equals(ROTA)) {
            res.sendRedirect(ROTA);
            return;
        }
        if (configurada && uri.equals(ROTA)) {
            res.sendRedirect("/entrar");
            return;
        }
        chain.doFilter(req, res);
    }
}
