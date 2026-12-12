package br.com.mirante.adaptadores.claudecode;

import static br.com.mirante.adaptadores.claudecode.DescricaoFerramenta.texto;
import static br.com.mirante.ingestao.domain.TipoEvento.*;

import br.com.mirante.ingestao.domain.EventoNormalizado;
import br.com.mirante.ingestao.domain.EventoNormalizado.Builder;
import br.com.mirante.ingestao.domain.TipoEvento;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import tools.jackson.databind.JsonNode;

public final class MapeadorTranscricao {

    public record Subagente(String id, String tipo, String descricao, String chamadaOrigem, String modelo) {}

    public record Contexto(String sessao, Subagente subagente, Instant dataArquivo) {
        Builder evento(JsonNode linha, TipoEvento tipo, String chave, Instant quando) {
            String sessaoDaLinha = texto(linha, "sessionId");
            Builder evento = EventoNormalizado.de(tipo, sessaoDaLinha == null ? sessao : sessaoDaLinha, chave, quando)
                    .diretorio(texto(linha, "cwd"))
                    .branch(texto(linha, "gitBranch"));
            if (subagente != null) {
                String agente = texto(linha, "agentId");
                evento.agente(agente == null ? subagente.id() : agente)
                        .nomeAgente(subagente.tipo())
                        .tarefaAgente(subagente.descricao())
                        .chamadaOrigem(subagente.chamadaOrigem())
                        .modelo(subagente.modelo());
            }
            return evento;
        }

        Instant quando(JsonNode linha) {
            String timestamp = texto(linha, "timestamp");
            return timestamp == null ? dataArquivo : Instant.parse(timestamp);
        }
    }

    public record Linha(List<EventoNormalizado> eventos, boolean temTituloPersonalizado) {}

    private MapeadorTranscricao() {}

    public static Linha mapear(JsonNode linha, Contexto contexto, Set<String> idsContados, boolean temTitulo) {
        String tipo = texto(linha, "type");
        if (tipo == null) {
            return new Linha(List.of(), temTitulo);
        }
        Instant quando = contexto.quando(linha);
        JsonNode mensagem = linha.path("message");
        String uuid = texto(linha, "uuid");
        List<EventoNormalizado> eventos = new ArrayList<>();
        switch (tipo) {
            case "user" -> usuario(linha, contexto, quando, mensagem.path("content"), eventos);
            case "assistant" -> assistente(linha, contexto, quando, uuid, mensagem, idsContados, eventos);
            case "custom-title" -> {
                String titulo = texto(linha, "customTitle");
                if (titulo != null) {
                    titulo(linha, contexto, quando, titulo, eventos);
                    temTitulo = true;
                }
            }
            case "agent-name" -> {
                if (!temTitulo) {
                    titulo(linha, contexto, quando, texto(linha, "agentName"), eventos);
                }
            }
            case "summary" -> titulo(linha, contexto, quando, texto(linha, "summary"), eventos);
            case "system" -> {
                if (uuid != null && "compact_boundary".equals(texto(linha, "subtype"))) {
                    eventos.add(contexto.evento(linha, MENSAGEM, "sistema:" + uuid, quando)
                            .resumo("Contexto compactado")
                            .build());
                }
            }
            default -> {}
        }
        return new Linha(eventos, temTitulo);
    }

    private static void usuario(
            JsonNode linha, Contexto contexto, Instant quando, JsonNode conteudo, List<EventoNormalizado> eventos) {
        if (conteudo.isString() && !linha.path("isMeta").asBoolean(false)) {
            prompt(linha, contexto, quando, conteudo.asString(), eventos);
        }
        if (!conteudo.isArray()) {
            return;
        }
        for (JsonNode item : conteudo) {
            String tipo = texto(item, "type");
            if ("tool_result".equals(tipo)) {
                String id = texto(item, "tool_use_id");
                if (id != null) {
                    eventos.add(contexto.evento(linha, FERRAMENTA_FIM, "ferramenta:" + id + ":fim", quando)
                            .dados(Map.of("erro", item.path("is_error").asBoolean(false)))
                            .build());
                }
            } else if ("text".equals(tipo) && !linha.path("isMeta").asBoolean(false)) {
                prompt(linha, contexto, quando, texto(item, "text"), eventos);
            }
        }
    }

    private static void prompt(
            JsonNode linha, Contexto contexto, Instant quando, String texto, List<EventoNormalizado> eventos) {
        if (texto == null || texto.isBlank()) {
            return;
        }
        String limpo = texto.strip();
        String abertura = "<command-name>";
        if (limpo.startsWith(abertura)) {
            int fim = limpo.indexOf("</command-name>", abertura.length());
            if (fim < 0) {
                return;
            }
            limpo = limpo.substring(abertura.length(), fim).strip();
        } else if (limpo.startsWith("<")) {
            return;
        }
        eventos.add(contexto.evento(linha, PROMPT, ChavesClaudeCode.prompt(limpo), quando)
                .resumo(limpo)
                .build());
    }

    private static void assistente(
            JsonNode linha,
            Contexto contexto,
            Instant quando,
            String uuid,
            JsonNode mensagem,
            Set<String> idsContados,
            List<EventoNormalizado> eventos) {
        String modelo = texto(mensagem, "model");
        JsonNode conteudo = mensagem.path("content");
        if (conteudo.isArray()) {
            for (int indice = 0; indice < conteudo.size(); indice++) {
                JsonNode item = conteudo.get(indice);
                String tipo = texto(item, "type");
                if ("tool_use".equals(tipo) && texto(item, "id") != null) {
                    String ferramenta = texto(item, "name");
                    Builder evento = contexto.evento(
                                    linha, FERRAMENTA_INICIO, "ferramenta:" + texto(item, "id") + ":inicio", quando)
                            .ferramenta(ferramenta)
                            .resumo(DescricaoFerramenta.de(ferramenta, item.path("input")));
                    if ("Agent".equals(ferramenta) || "Task".equals(ferramenta)) {
                        evento.dados(Map.of("subagente", true));
                    }
                    eventos.add(modelo(evento, modelo).build());
                } else if ("text".equals(tipo) && uuid != null) {
                    eventos.add(modelo(contexto.evento(linha, MENSAGEM, "msg:" + uuid + ":" + indice, quando), modelo)
                            .resumo(texto(item, "text"))
                            .build());
                }
            }
        }

        JsonNode usage = mensagem.path("usage");
        String id = texto(mensagem, "id");
        if (usage.isObject() && id != null && idsContados.add(id)) {
            long entrada = usage.path("input_tokens").asLong(0)
                    + usage.path("cache_creation_input_tokens").asLong(0);
            long saida = usage.path("output_tokens").asLong(0);
            eventos.add(modelo(contexto.evento(linha, METADADOS, "meta", quando), modelo)
                    .tokens(entrada, saida)
                    .build());
        }
        if (uuid != null && contexto.subagente() == null && "end_turn".equals(texto(mensagem, "stop_reason"))) {
            eventos.add(modelo(contexto.evento(linha, OCIOSO, "ocioso:" + uuid, quando), modelo)
                    .build());
        }
        if (uuid != null && linha.path("isApiErrorMessage").asBoolean(false)) {
            String textoErro = textos(conteudo);
            if (LimiteClaudeCode.ehLimite(texto(linha, "error"), textoErro)) {
                Instant retomarEm = LimiteClaudeCode.retomarEm(textoErro, quando, java.time.ZoneId.systemDefault());
                Map<String, Object> dados = new java.util.LinkedHashMap<>();
                dados.put("limite", "claude");
                if (retomarEm != null) {
                    dados.put("retomarEm", retomarEm.toString());
                }
                eventos.add(modelo(contexto.evento(linha, LIMITE_USO, "limite:" + uuid, quando), modelo)
                        .resumo(textoErro == null ? "Limite de uso atingido" : textoErro)
                        .dados(dados)
                        .build());
            } else {
                eventos.add(modelo(contexto.evento(linha, ERRO, "erro:" + uuid, quando), modelo)
                        .resumo("Erro na API")
                        .build());
            }
        }
    }

    private static String textos(JsonNode conteudo) {
        if (conteudo.isString()) {
            return conteudo.asString();
        }
        StringBuilder sb = new StringBuilder();
        for (JsonNode item : conteudo) {
            String t = texto(item, "text");
            if (t != null) {
                sb.append(sb.isEmpty() ? "" : " ").append(t);
            }
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    private static Builder modelo(Builder evento, String modelo) {
        return modelo == null ? evento : evento.modelo(modelo);
    }

    private static void titulo(
            JsonNode linha, Contexto contexto, Instant quando, String titulo, List<EventoNormalizado> eventos) {
        if (titulo != null) {
            eventos.add(contexto.evento(linha, METADADOS, "meta", quando)
                    .tituloSessao(titulo)
                    .build());
        }
    }
}
