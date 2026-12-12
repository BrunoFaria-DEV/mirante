package br.com.mirante.adaptadores.claudecode;

import br.com.mirante.shared.security.Tokens;

final class ChavesClaudeCode {

    private ChavesClaudeCode() {}

    static String prompt(String texto) {
        return "prompt:" + Tokens.hash(texto.strip()).substring(0, 32);
    }
}
