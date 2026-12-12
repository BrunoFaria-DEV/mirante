package br.com.mirante.shared.auditoria;

import java.util.Map;

/** Evento de domínio publicado pelo {@link Auditor}; gravado por {@link GravadorAuditoria} na mesma transação. */
public record RegistroAuditoria(String entidade, Long entidadeId, AcaoAuditoria acao, Map<String, Object> alteracoes) {}
