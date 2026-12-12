package br.com.mirante.retomada.domain;

import java.util.List;

/**
 * Modelo fixo, por adaptador, do comando que continua uma sessão parada. Os argumentos vão direto ao
 * {@link ProcessBuilder} (sem shell); o id da sessão já chega validado.
 */
public interface ComandoDeRetomada {

    /** Tipo de fonte atendido (ex.: CODEX). */
    String tipoFonte();

    /** Nome do executável (procurado no PATH e nas pastas usuais de instalação). */
    String executavel();

    /** Argumentos depois do executável. */
    List<String> argumentos(String idSessao, String instrucao);
}
