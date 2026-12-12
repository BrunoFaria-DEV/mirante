package br.com.mirante.adaptadores.claudecode;

import static br.com.mirante.adaptadores.claudecode.DescricaoFerramenta.texto;
import static br.com.mirante.ingestao.domain.TipoEvento.*;

import br.com.mirante.ingestao.domain.EventoNormalizado;
import br.com.mirante.ingestao.domain.EventoNormalizado.Builder;
import br.com.mirante.ingestao.domain.TipoEvento;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import tools.jackson.databind.JsonNode;

public final class MapeadorHooks {

    private MapeadorHooks() {}

    public static List<EventoNormalizado> mapear(JsonNode payload, Instant agora) {
        String sessao = texto(payload, "session_id");
        String nome = texto(payload, "hook_event_name");
        if (sessao == null || sessao.isBlank() || nome == null) {
            return List.of();
        }
        String agente = texto(payload, "agent_id");
        long millis = agora.toEpochMilli();
        Builder evento =
                switch (nome) {
                    case "SessionStart" ->
                        EventoNormalizado.de(SESSAO_INICIO, sessao, "hook:sessao-inicio:" + millis, agora)
                                .dados(dados(payload, "source"));
                    case "SessionEnd" ->
                        EventoNormalizado.de(SESSAO_FIM, sessao, "hook:sessao-fim:" + millis, agora)
                                .dados(dados(payload, "reason"));
                    case "UserPromptSubmit" -> prompt(payload, sessao, agora);
                    case "PreToolUse", "PostToolUse", "PostToolUseFailure" ->
                        ferramenta(payload, sessao, agente, nome, agora);
                    case "Notification" -> notificacao(payload, sessao, agora);
                    case "Stop" -> EventoNormalizado.de(OCIOSO, sessao, "hook:ocioso:" + millis, agora);
                    case "SubagentStart", "SubagentStop" -> subagente(payload, sessao, agente, nome, agora);
                    case "PreCompact" ->
                        EventoNormalizado.de(MENSAGEM, sessao, "hook:compactar:" + millis, agora)
                                .resumo("Compactando o contexto");
                    default -> null;
                };
        return evento == null
                ? List.of()
                : List.of(evento.diretorio(texto(payload, "cwd")).build());
    }

    private static Builder prompt(JsonNode payload, String sessao, Instant agora) {
        String prompt = texto(payload, "prompt");
        return prompt == null
                ? null
                : EventoNormalizado.de(PROMPT, sessao, ChavesClaudeCode.prompt(prompt), agora)
                        .resumo(prompt);
    }

    private static Builder ferramenta(JsonNode payload, String sessao, String agente, String hook, Instant agora) {
        boolean inicio = "PreToolUse".equals(hook);
        String fase = inicio ? "inicio" : "fim";
        String id = texto(payload, "tool_use_id");
        String chave = id == null || id.isBlank()
                ? "hook:ferramenta-" + fase + ":" + agora.toEpochMilli()
                : "ferramenta:" + id + ":" + fase;
        String nome = texto(payload, "tool_name");
        String descricao = DescricaoFerramenta.de(nome, payload.path("tool_input"));
        Builder evento = EventoNormalizado.de(inicio ? FERRAMENTA_INICIO : FERRAMENTA_FIM, sessao, chave, agora)
                .agente(agente)
                .ferramenta(nome)
                .resumo(descricao);
        if ("PostToolUseFailure".equals(hook)) {
            String erro = texto(payload, "error");
            String detalhe = erro != null ? erro : descricao;
            evento.dados(Map.of("erro", true)).resumo("falhou: " + (detalhe == null ? "erro na ferramenta" : detalhe));
        }
        return evento;
    }

    private static Builder notificacao(JsonNode payload, String sessao, Instant agora) {
        String mensagem = texto(payload, "message");
        boolean ocioso = "idle_prompt".equals(texto(payload, "notification_type"))
                || (mensagem != null && mensagem.toLowerCase(Locale.ROOT).contains("waiting for your input"));
        return EventoNormalizado.de(
                        ocioso ? OCIOSO : AGUARDANDO, sessao, "hook:notificacao:" + agora.toEpochMilli(), agora)
                .resumo(ocioso ? null : mensagem);
    }

    private static Builder subagente(JsonNode payload, String sessao, String agente, String hook, Instant agora) {
        if (agente == null || agente.isBlank()) {
            return null;
        }
        boolean inicio = "SubagentStart".equals(hook);
        TipoEvento tipo = inicio ? SUBAGENTE_INICIO : SUBAGENTE_FIM;
        return EventoNormalizado.de(tipo, sessao, "subagente:" + agente + (inicio ? ":inicio" : ":fim"), agora)
                .agente(agente)
                .nomeAgente(inicio ? texto(payload, "agent_type") : null);
    }

    private static Map<String, Object> dados(JsonNode payload, String campo) {
        String valor = texto(payload, campo);
        return valor == null ? Map.of() : Map.of(campo, valor);
    }
}
