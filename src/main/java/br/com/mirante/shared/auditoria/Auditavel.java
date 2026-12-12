package br.com.mirante.shared.auditoria;

import java.util.Map;

/**
 * Entidade cujas alterações vão para a tabela {@code auditoria}. Declara só os campos relevantes
 * (campos grandes ou sensíveis, como senha e token, ficam de fora).
 */
public interface Auditavel {

    String entidadeAuditoria();

    Long getId();

    Map<String, Object> camposAuditados();
}
