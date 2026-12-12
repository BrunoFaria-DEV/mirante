package br.com.mirante.ingestao.app;

import br.com.mirante.ingestao.domain.TipoFonte;

/** Principal das requisições da API. Nos controllers: {@code @AuthenticationPrincipal FonteAutenticada fonte}. */
public record FonteAutenticada(long id, String nome, TipoFonte tipo) {}
