package br.com.mirante.shared.erro;

/** Registro inexistente: vira 404 (página própria nas telas, ProblemDetails na API). */
public class NaoEncontradoException extends RuntimeException {

    public NaoEncontradoException(String mensagem) {
        super(mensagem);
    }

    public static NaoEncontradoException de(String entidade) {
        return new NaoEncontradoException(entidade + " não encontrado(a).");
    }
}
