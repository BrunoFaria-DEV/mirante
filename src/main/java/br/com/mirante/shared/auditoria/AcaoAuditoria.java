package br.com.mirante.shared.auditoria;

public enum AcaoAuditoria {
    CRIACAO,
    ALTERACAO,
    EXCLUSAO,
    /** Execução de comando local (ex.: retomada de agente). */
    EXECUCAO
}
