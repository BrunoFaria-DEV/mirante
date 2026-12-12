package br.com.mirante.shared.erro;

/** Violação de regra de negócio: nas telas vira flash "warning"; na API, 422. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
