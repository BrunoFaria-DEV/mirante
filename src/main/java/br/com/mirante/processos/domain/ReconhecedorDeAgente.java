package br.com.mirante.processos.domain;

import java.util.Optional;

/**
 * Cada adaptador diz como reconhecer os processos da sua ferramenta (ex.: {@code claude --resume=<id>},
 * {@code codex exec resume <id>}). O monitor pega o processo mais alto da árvore que for reconhecido.
 */
public interface ReconhecedorDeAgente {

    /** Tipo de fonte da ferramenta (ex.: CLAUDE_CODE). */
    String tipoFonte();

    /** Nome curto usado para achar, nos comandos do agente pai, quem abriu esta sessão (ex.: "codex"). */
    String nomeComando();

    /** Reconhece o processo; o id da sessão pode vir vazio quando a linha de comando não o traz. */
    Optional<Reconhecido> reconhecer(ProcessoSo processo);

    record Reconhecido(String tipoFonte, String idSessao) {}
}
