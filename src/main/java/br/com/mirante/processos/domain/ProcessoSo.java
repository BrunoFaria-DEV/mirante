package br.com.mirante.processos.domain;

import java.util.List;

/**
 * Um processo do sistema operacional numa leitura. {@code ticksCpu} é o tempo de CPU acumulado (usuário + sistema) em
 * ticks do relógio; {@code arquivosAbertos} só é preenchido quando pedido (é caro).
 */
public record ProcessoSo(
        long pid,
        long ppid,
        String executavel,
        List<String> argumentos,
        String diretorio,
        long ticksCpu,
        long memoriaKb,
        long inicio) {

    public String linhaDeComando() {
        return String.join(" ", argumentos);
    }

    /** Nome do executável sem caminho (ex.: /usr/bin/codex → codex). */
    public String nome() {
        String e = argumentos.isEmpty() ? executavel : argumentos.getFirst();
        if (e == null) {
            return "";
        }
        return e.substring(e.lastIndexOf('/') + 1);
    }
}
