package br.com.mirante.monitoramento.domain;

import java.util.UUID;

/** Publicado quando uma sessão muda; depois do commit vira notificação SSE para as telas. */
public record AtividadeRegistrada(UUID sessao) {}
