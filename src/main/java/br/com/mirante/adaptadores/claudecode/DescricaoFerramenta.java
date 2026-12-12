package br.com.mirante.adaptadores.claudecode;

import tools.jackson.databind.JsonNode;

public final class DescricaoFerramenta {

    private DescricaoFerramenta() {}

    public static String de(String nome, JsonNode input) {
        if (nome == null) {
            return primeiroTexto(input);
        }
        return switch (nome) {
            case "Bash" -> texto(input, "command");
            case "Read", "Edit", "Write", "MultiEdit", "NotebookEdit" ->
                primeiroNaoNulo(texto(input, "file_path"), texto(input, "notebook_path"));
            case "Grep", "Glob" -> juntar(texto(input, "pattern"), texto(input, "path"), " em ");
            case "WebFetch" -> texto(input, "url");
            case "WebSearch" -> texto(input, "query");
            case "Agent", "Task" -> texto(input, "description");
            case "Skill" -> texto(input, "skill");
            case "TodoWrite" -> "atualizou a lista de tarefas";
            // MCP: o nome da ferramenta já aparece ao lado do resumo; o resumo traz só o argumento principal.
            default -> primeiroTexto(input);
        };
    }

    static String texto(JsonNode objeto, String campo) {
        JsonNode valor = objeto.path(campo);
        return valor.isString() ? valor.asString() : null;
    }

    private static String primeiroTexto(JsonNode input) {
        if (input.isString()) {
            return input.asString();
        }
        return input.properties().stream()
                .map(java.util.Map.Entry::getValue)
                .filter(JsonNode::isString)
                .map(JsonNode::asString)
                .findFirst()
                .orElse(null);
    }

    private static String primeiroNaoNulo(String primeiro, String segundo) {
        return primeiro == null ? segundo : primeiro;
    }

    private static String juntar(String primeiro, String segundo, String separador) {
        if (primeiro == null) {
            return segundo;
        }
        return segundo == null ? primeiro : primeiro + separador + segundo;
    }
}
