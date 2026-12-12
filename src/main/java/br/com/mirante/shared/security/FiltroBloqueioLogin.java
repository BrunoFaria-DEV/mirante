package br.com.mirante.shared.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.web.filter.OncePerRequestFilter;

/** Recusa o POST de login enquanto o e-mail + IP estiver bloqueado. */
class FiltroBloqueioLogin extends OncePerRequestFilter {

    private final TentativasLogin tentativas;

    FiltroBloqueioLogin(TentativasLogin tentativas) {
        this.tentativas = tentativas;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        if ("POST".equals(req.getMethod())
                && "/entrar".equals(req.getRequestURI())
                && tentativas.bloqueado(req.getParameter("email"), req.getRemoteAddr())) {
            res.sendRedirect("/entrar?bloqueado");
            return;
        }
        chain.doFilter(req, res);
    }
}
