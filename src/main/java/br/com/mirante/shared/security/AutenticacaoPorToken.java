package br.com.mirante.shared.security;

import java.util.Optional;
import org.springframework.security.core.Authentication;

/** Autentica clientes de máquina da API ({@code Authorization: Bearer <token>}). Implementado pelo módulo de ingestão. */
public interface AutenticacaoPorToken {

    Optional<Authentication> autenticar(String token);
}
