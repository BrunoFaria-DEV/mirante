package br.com.mirante.ingestao.app;

import br.com.mirante.ingestao.domain.FonteRepository;
import br.com.mirante.shared.security.AutenticacaoPorToken;
import br.com.mirante.shared.security.Tokens;
import java.util.List;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Autentica a API pelo token da fonte. O principal é a {@link FonteAutenticada}. */
@Service
class AutenticacaoFontes implements AutenticacaoPorToken {

    private final FonteRepository fontes;

    AutenticacaoFontes(FonteRepository fontes) {
        this.fontes = fontes;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<Authentication> autenticar(String token) {
        if (token == null || token.isBlank()) {
            return Optional.empty();
        }
        return fontes.findByTokenHashAndAtivaTrue(Tokens.hash(token))
                .map(f -> UsernamePasswordAuthenticationToken.authenticated(
                        new FonteAutenticada(f.getId(), f.getNome(), f.getTipo()),
                        null,
                        List.of(new SimpleGrantedAuthority("INGESTAO"))));
    }
}
