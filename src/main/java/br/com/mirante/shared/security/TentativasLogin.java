package br.com.mirante.shared.security;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.context.event.EventListener;
import org.springframework.security.authentication.event.AuthenticationFailureBadCredentialsEvent;
import org.springframework.security.authentication.event.AuthenticationSuccessEvent;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.stereotype.Component;

/** Bloqueia o login por 15 minutos após 5 erros seguidos do mesmo e-mail + IP. */
@Component
public class TentativasLogin {

    private static final int LIMITE = 5;
    private static final Duration BLOQUEIO = Duration.ofMinutes(15);

    private record Contagem(int erros, Instant ultimo) {}

    private final Map<String, Contagem> contagens = new ConcurrentHashMap<>();

    public boolean bloqueado(String email, String ip) {
        Contagem c = contagens.get(chave(email, ip));
        if (c == null) {
            return false;
        }
        if (c.ultimo().plus(BLOQUEIO).isBefore(Instant.now())) {
            contagens.remove(chave(email, ip));
            return false;
        }
        return c.erros() >= LIMITE;
    }

    @EventListener
    void falhou(AuthenticationFailureBadCredentialsEvent e) {
        String ip = ip(e.getAuthentication().getDetails());
        contagens.merge(
                chave(e.getAuthentication().getName(), ip),
                new Contagem(1, Instant.now()),
                (a, b) -> new Contagem(a.erros() + 1, Instant.now()));
    }

    @EventListener
    void entrou(AuthenticationSuccessEvent e) {
        contagens.remove(
                chave(e.getAuthentication().getName(), ip(e.getAuthentication().getDetails())));
    }

    private static String ip(Object detalhes) {
        return detalhes instanceof WebAuthenticationDetails w ? w.getRemoteAddress() : "";
    }

    private static String chave(String email, String ip) {
        return (email == null ? "" : email.toLowerCase()) + "|" + ip;
    }
}
