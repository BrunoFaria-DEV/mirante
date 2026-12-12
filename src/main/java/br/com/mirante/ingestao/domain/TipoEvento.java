package br.com.mirante.ingestao.domain;

/**
 * Tipos de evento do contrato de ingestão (versão 1). {@link #METADADOS} só atualiza dados da sessão/agente
 * (título, modelo, tokens) e não aparece na linha do tempo.
 */
public enum TipoEvento {
    SESSAO_INICIO,
    SESSAO_FIM,
    PROMPT,
    FERRAMENTA_INICIO,
    FERRAMENTA_FIM,
    MENSAGEM,
    AGUARDANDO,
    OCIOSO,
    SUBAGENTE_INICIO,
    SUBAGENTE_FIM,
    ERRO,
    METADADOS
}
