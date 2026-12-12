package br.com.mirante.monitoramento.domain;

import java.time.Instant;
import java.util.UUID;

/**
 * Publicado quando uma sessão para por limite de uso (cota). {@code retomarEm} é quando a ferramenta disse que a
 * cota volta (nulo se ela não informou). O módulo de retomada agenda a continuação a partir daqui.
 */
public record LimiteDeUsoAtingido(long sessaoId, UUID sessao, Instant retomarEm, String motivo, Instant ocorridoEm) {}
