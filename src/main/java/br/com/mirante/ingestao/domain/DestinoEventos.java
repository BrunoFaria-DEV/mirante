package br.com.mirante.ingestao.domain;

/**
 * Porta de saída da ingestão: quem registra o evento normalizado (implementado pelo módulo de monitoramento).
 * Assim a ingestão não depende do domínio de monitoramento.
 */
public interface DestinoEventos {

    /** Registra o evento; devolve {@code false} quando ele já existia (mesma chave na mesma sessão). */
    boolean registrar(long fonteId, EventoNormalizado evento);
}
