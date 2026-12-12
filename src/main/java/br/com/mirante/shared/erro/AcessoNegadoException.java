package br.com.mirante.shared.erro;

/** Acesso a registro que o usuário não pode ver/alterar: 403. */
public class AcessoNegadoException extends RuntimeException {

    public AcessoNegadoException(String mensagem) {
        super(mensagem);
    }
}
