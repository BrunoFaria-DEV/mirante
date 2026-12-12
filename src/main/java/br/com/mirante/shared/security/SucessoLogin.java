package br.com.mirante.shared.security;

import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.SavedRequestAwareAuthenticationSuccessHandler;
import org.springframework.stereotype.Component;

/** Depois do login: publica {@link LoginRealizado} (o módulo de acesso registra o último acesso) e vai ao painel. */
@Component
public class SucessoLogin extends SavedRequestAwareAuthenticationSuccessHandler {

    public record LoginRealizado(Long usuarioId) {}

    private final ApplicationEventPublisher eventos;

    public SucessoLogin(ApplicationEventPublisher eventos) {
        this.eventos = eventos;
        setDefaultTargetUrl("/painel");
    }

    @Override
    public void onAuthenticationSuccess(HttpServletRequest req, HttpServletResponse res, Authentication auth)
            throws ServletException, IOException {
        if (auth.getPrincipal() instanceof UsuarioLogado u) {
            eventos.publishEvent(new LoginRealizado(u.id()));
        }
        super.onAuthenticationSuccess(req, res, auth);
    }
}
