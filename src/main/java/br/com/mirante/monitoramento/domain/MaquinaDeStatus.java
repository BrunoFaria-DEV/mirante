package br.com.mirante.monitoramento.domain;

import br.com.mirante.ingestao.domain.TipoEvento;
import java.util.Collection;

/** Regras puras de status: como cada evento muda o agente e como os agentes definem a sessão. */
public final class MaquinaDeStatus {

    private MaquinaDeStatus() {}

    private static final java.util.Set<TipoEvento> VOLTA_DA_COTA = java.util.EnumSet.of(
            TipoEvento.PROMPT,
            TipoEvento.FERRAMENTA_INICIO,
            TipoEvento.SUBAGENTE_INICIO,
            TipoEvento.AGUARDANDO,
            TipoEvento.SESSAO_FIM);

    public static StatusAgente proximo(StatusAgente atual, TipoEvento evento, TipoAgente tipo) {
        // Subagente concluído não volta: eventos atrasados não o "ressuscitam".
        if (atual == StatusAgente.CONCLUIDO && tipo == TipoAgente.SUBAGENTE) {
            return atual;
        }
        // Sem cota só sai quando o agente volta a trabalhar de fato (comandos em andamento terminam depois do erro).
        if (atual == StatusAgente.SEM_COTA && !VOLTA_DA_COTA.contains(evento)) {
            return atual;
        }
        return switch (evento) {
            case PROMPT, FERRAMENTA_FIM, MENSAGEM, SUBAGENTE_INICIO -> StatusAgente.PENSANDO;
            case FERRAMENTA_INICIO -> StatusAgente.EXECUTANDO;
            case AGUARDANDO -> StatusAgente.AGUARDANDO;
            case OCIOSO, SESSAO_INICIO -> StatusAgente.OCIOSO;
            case SESSAO_FIM, SUBAGENTE_FIM -> StatusAgente.CONCLUIDO;
            case ERRO -> StatusAgente.ERRO;
            case LIMITE_USO -> StatusAgente.SEM_COTA;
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
        if (agentes.contains(StatusAgente.SEM_COTA)) {
            return StatusSessao.AGUARDANDO_COTA;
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
            case LIMITE_USO -> juntar("Sem cota", resumo);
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
