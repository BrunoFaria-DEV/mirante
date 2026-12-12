package br.com.mirante.adaptadores.codex;

import static br.com.mirante.ingestao.domain.TipoEvento.*;

import br.com.mirante.ingestao.domain.EventoNormalizado;
import br.com.mirante.ingestao.domain.TipoEvento;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import tools.jackson.databind.JsonNode;

/**
 * Traduz as linhas do rollout do Codex CLI ({@code ~/.codex/sessions/**}/rollout-*.jsonl) para eventos normalizados
 * e leituras de cota. Classe pura: o estado entre linhas fica em {@link Estado}, mantido pelo leitor.
 */
public final class MapeadorCodex {

    static final String ERRO_LIMITE = "usage_limit_exceeded";
    private static final Pattern TENTAR_AS =
            Pattern.compile("try again at (\\d{1,2}:\\d{2}\\s*[AP]M)", Pattern.CASE_INSENSITIVE);
    private static final DateTimeFormatter HORA_EN = DateTimeFormatter.ofPattern("h:mm a", Locale.US);

    /** Estado por arquivo: o que já foi visto antes desta linha. */
    public static final class Estado {
        String sessao;
        boolean temTitulo;
        long entradaTotal;
        long saidaTotal;
        Instant resetPrimario;
    }

    /** Leitura de um limite de uso. */
    public record LeituraCota(
            String limite, Integer janelaMinutos, double percentual, Instant resetaEm, Instant quando) {}

    public record Resultado(List<EventoNormalizado> eventos, List<LeituraCota> cotas) {
        static final Resultado VAZIO = new Resultado(List.of(), List.of());
    }

    private MapeadorCodex() {}

    public static Resultado mapear(JsonNode linha, Estado estado, String sessaoDoArquivo, ZoneId fuso) {
        String tipo = texto(linha, "type");
        JsonNode p = linha.path("payload");
        Instant quando = quando(linha);
        if (tipo == null || quando == null) {
            return Resultado.VAZIO;
        }
        if (estado.sessao == null) {
            estado.sessao = sessaoDoArquivo;
        }
        List<EventoNormalizado> eventos = new ArrayList<>();
        List<LeituraCota> cotas = new ArrayList<>();
        switch (tipo) {
            case "session_meta" -> {
                String id = texto(p, "id");
                if (id != null) {
                    estado.sessao = id;
                }
                Map<String, Object> dados = new LinkedHashMap<>();
                colocar(dados, "origem", texto(p, "originator"));
                colocar(dados, "modo", texto(p, "source"));
                colocar(dados, "versao", texto(p, "cli_version"));
                eventos.add(evento(SESSAO_INICIO, estado, "codex:inicio", quando)
                        .diretorio(texto(p, "cwd"))
                        .resumo("Sessão do Codex iniciada")
                        .dados(dados)
                        .build());
            }
            case "turn_context" ->
                eventos.add(evento(METADADOS, estado, "meta", quando)
                        .modelo(texto(p, "model"))
                        .diretorio(texto(p, "cwd"))
                        .build());
            case "event_msg" -> eventoMsg(p, estado, quando, fuso, eventos, cotas);
            default -> {}
        }
        return new Resultado(eventos, cotas);
    }

    private static void eventoMsg(
            JsonNode p,
            Estado estado,
            Instant quando,
            ZoneId fuso,
            List<EventoNormalizado> eventos,
            List<LeituraCota> cotas) {
        switch (String.valueOf(texto(p, "type"))) {
            case "item_completed" -> item(p.path("item"), estado, quando, eventos);
            case "token_count" -> {
                JsonNode total = p.path("info").path("total_token_usage");
                if (total.isObject()) {
                    long entrada = total.path("input_tokens").asLong(0)
                            - total.path("cached_input_tokens").asLong(0);
                    long saida = total.path("output_tokens").asLong(0);
                    long deltaEntrada = Math.max(0, entrada - estado.entradaTotal);
                    long deltaSaida = Math.max(0, saida - estado.saidaTotal);
                    estado.entradaTotal = Math.max(estado.entradaTotal, entrada);
                    estado.saidaTotal = Math.max(estado.saidaTotal, saida);
                    if (deltaEntrada > 0 || deltaSaida > 0) {
                        eventos.add(evento(METADADOS, estado, "meta", quando)
                                .tokens(deltaEntrada, deltaSaida)
                                .build());
                    }
                }
                JsonNode limites = p.path("rate_limits");
                String id = texto(limites, "limit_id");
                for (String janela : List.of("primary", "secondary")) {
                    JsonNode l = limites.path(janela);
                    if (l.isObject() && l.has("used_percent")) {
                        Instant reset = l.path("resets_at").isNumber()
                                ? Instant.ofEpochSecond(l.path("resets_at").asLong())
                                : null;
                        if ("primary".equals(janela)) {
                            estado.resetPrimario = reset;
                        }
                        Integer minutos = l.path("window_minutes").isNumber()
                                ? l.path("window_minutes").asInt()
                                : null;
                        cotas.add(new LeituraCota(
                                (id == null ? "codex" : id) + ":" + janela,
                                minutos,
                                l.path("used_percent").asDouble(),
                                reset,
                                quando));
                    }
                }
            }
            case "task_complete" -> {
                String turno = texto(p, "turn_id");
                JsonNode erro = p.path("error");
                if (erro.isObject()) {
                    String mensagem = texto(erro, "message");
                    if (ERRO_LIMITE.equals(texto(erro, "codex_error_info"))) {
                        Instant retomarEm = horaDeRetorno(mensagem, quando, fuso);
                        if (retomarEm == null) {
                            retomarEm = estado.resetPrimario;
                        }
                        Map<String, Object> dados = new LinkedHashMap<>();
                        colocar(dados, "retomarEm", retomarEm == null ? null : retomarEm.toString());
                        dados.put("limite", "codex");
                        eventos.add(evento(LIMITE_USO, estado, "codex:limite:" + turno, quando)
                                .resumo(mensagem)
                                .dados(dados)
                                .build());
                    } else {
                        eventos.add(evento(ERRO, estado, "codex:erro:" + turno, quando)
                                .resumo(mensagem)
                                .build());
                    }
                } else {
                    eventos.add(evento(OCIOSO, estado, "codex:fim:" + turno, quando)
                            .resumo(texto(p, "last_agent_message"))
                            .build());
                }
            }
            case "turn_aborted" ->
                eventos.add(evento(OCIOSO, estado, "codex:abortado:" + texto(p, "turn_id"), quando)
                        .resumo("Turno interrompido")
                        .build());
            default -> {}
        }
    }

    private static void item(JsonNode item, Estado estado, Instant quando, List<EventoNormalizado> eventos) {
        String id = texto(item, "id");
        if (id == null) {
            return;
        }
        switch (String.valueOf(texto(item, "type"))) {
            case "UserMessage" -> {
                String texto = textoDoConteudo(item.path("content"));
                if (texto == null || texto.startsWith("<")) {
                    return;
                }
                var e = evento(PROMPT, estado, "codex:" + id, quando).resumo(texto);
                if (!estado.temTitulo) {
                    estado.temTitulo = true;
                    String primeira = texto.strip().lines().findFirst().orElse("");
                    e.tituloSessao(primeira.length() > 120 ? primeira.substring(0, 119) + "…" : primeira);
                }
                eventos.add(e.build());
            }
            case "AgentMessage" -> {
                String texto = textoDoConteudo(item.path("content"));
                if (texto != null) {
                    eventos.add(evento(MENSAGEM, estado, "codex:" + id, quando)
                            .resumo(texto)
                            .build());
                }
            }
            case "CommandExecution" -> {
                String comando = comando(item);
                Instant inicio = quando.minus(duracao(item.path("duration")));
                int codigo = item.path("exit_code").asInt(0);
                Map<String, Object> dados = new LinkedHashMap<>();
                dados.put("codigoSaida", codigo);
                dados.put("erro", codigo != 0);
                colocar(dados, "pid", texto(item, "process_id"));
                eventos.add(evento(FERRAMENTA_INICIO, estado, "ferramenta:" + id + ":inicio", inicio)
                        .ferramenta("shell")
                        .resumo(comando)
                        .build());
                eventos.add(evento(FERRAMENTA_FIM, estado, "ferramenta:" + id + ":fim", quando)
                        .ferramenta("shell")
                        .resumo(codigo == 0 ? comando : "falhou (" + codigo + "): " + comando)
                        .dados(dados)
                        .build());
            }
            default -> {}
        }
    }

    /** "try again at 6:05 PM" → próximo instante com essa hora no fuso local. */
    static Instant horaDeRetorno(String mensagem, Instant agora, ZoneId fuso) {
        if (mensagem == null) {
            return null;
        }
        Matcher m = TENTAR_AS.matcher(mensagem);
        if (!m.find()) {
            return null;
        }
        try {
            LocalTime hora = LocalTime.parse(m.group(1).toUpperCase(Locale.US).replaceAll("\\s+", " "), HORA_EN);
            LocalDate dia = agora.atZone(fuso).toLocalDate();
            Instant candidato = dia.atTime(hora).atZone(fuso).toInstant();
            return candidato.isBefore(agora) ? candidato.plus(Duration.ofDays(1)) : candidato;
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String comando(JsonNode item) {
        JsonNode parsed = item.path("parsed_cmd");
        if (parsed.isArray() && !parsed.isEmpty() && texto(parsed.get(0), "cmd") != null) {
            return texto(parsed.get(0), "cmd");
        }
        JsonNode cmd = item.path("command");
        if (cmd.isArray() && !cmd.isEmpty()) {
            return cmd.get(cmd.size() - 1).asString("");
        }
        return texto(item, "command");
    }

    private static Duration duracao(JsonNode d) {
        if (!d.isObject()) {
            return Duration.ZERO;
        }
        return Duration.ofSeconds(d.path("secs").asLong(0), d.path("nanos").asLong(0));
    }

    private static String textoDoConteudo(JsonNode conteudo) {
        if (conteudo.isString()) {
            return conteudo.asString();
        }
        StringBuilder sb = new StringBuilder();
        for (JsonNode parte : conteudo) {
            String t = texto(parte, "text");
            if (t != null) {
                sb.append(sb.isEmpty() ? "" : "\n").append(t);
            }
        }
        return sb.isEmpty() ? null : sb.toString();
    }

    private static EventoNormalizado.Builder evento(TipoEvento tipo, Estado estado, String chave, Instant quando) {
        return EventoNormalizado.de(tipo, estado.sessao, chave, quando);
    }

    private static Instant quando(JsonNode linha) {
        String t = texto(linha, "timestamp");
        try {
            return t == null ? null : Instant.parse(t);
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    static String texto(JsonNode no, String campo) {
        JsonNode v = no == null ? null : no.path(campo);
        return v != null && v.isString() ? v.asString() : null;
    }

    private static void colocar(Map<String, Object> dados, String chave, Object valor) {
        if (valor != null) {
            dados.put(chave, valor);
        }
    }
}
