package br.com.mirante.monitoramento.domain;

import br.com.mirante.ingestao.domain.TipoEvento;
import java.util.Collection;

/** Regras puras de status: como cada evento muda o agente e como os agentes definem a sessão. */
public final class MaquinaDeStatus {

    private MaquinaDeStatus() {}

    public static StatusAgente proximo(StatusAgente atual, TipoEvento evento, TipoAgente tipo) {
        // Subagente concluído não volta: eventos atrasados não o "ressuscitam".
        if (atual == StatusAgente.CONCLUIDO && tipo == TipoAgente.SUBAGENTE) {
            return atual;
        }
        return switch (evento) {
            case PROMPT, FERRAMENTA_FIM, MENSAGEM, SUBAGENTE_INICIO -> StatusAgente.PENSANDO;
            case FERRAMENTA_INICIO -> StatusAgente.EXECUTANDO;
            case AGUARDANDO -> StatusAgente.AGUARDANDO;
            case OCIOSO, SESSAO_INICIO -> StatusAgente.OCIOSO;
            case SESSAO_FIM, SUBAGENTE_FIM -> StatusAgente.CONCLUIDO;
            case ERRO -> StatusAgente.ERRO;
            case METADADOS -> atual;
        };
    }

    /** Status da sessão a partir dos agentes. */
    public static StatusSessao daSessao(boolean encerrada, Collection<StatusAgente> agentes) {
        if (encerrada) {
            return StatusSessao.ENCERRADA;
        }
        if (agentes.contains(StatusAgente.AGUARDANDO)) {
            return StatusSessao.AGUARDANDO;
        }
        if (agentes.stream().anyMatch(StatusAgente::trabalhando)) {
            return StatusSessao.ATIVA;
        }
        return StatusSessao.OCIOSA;
    }

    /** Texto de "o que está fazendo agora" para o agente, ou nulo quando não está fazendo nada. */
    public static String atividade(TipoEvento evento, String ferramenta, String resumo) {
        return switch (evento) {
            case FERRAMENTA_INICIO -> juntar(ferramenta, resumo);
            case PROMPT -> juntar("Respondendo", resumo);
            case SUBAGENTE_INICIO -> juntar("Iniciando", resumo);
            case AGUARDANDO -> resumo == null ? "Aguardando você" : resumo;
            case FERRAMENTA_FIM, MENSAGEM -> "Pensando";
            case ERRO -> juntar("Erro", resumo);
            default -> null;
        };
    }

    private static String juntar(String a, String b) {
        if (b == null || b.isBlank()) {
            return a;
        }
        return a == null ? b : a + ": " + b;
    }
}
