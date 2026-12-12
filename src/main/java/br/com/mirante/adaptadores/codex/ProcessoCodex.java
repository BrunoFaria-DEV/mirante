package br.com.mirante.adaptadores.codex;

import br.com.mirante.processos.domain.ProcessoSo;
import br.com.mirante.processos.domain.ReconhecedorDeAgente;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Reconhece o processo do Codex CLI ({@code codex exec ...}, {@code codex exec resume <id>}, {@code codex resume <id>}). */
@Component
class ProcessoCodex implements ReconhecedorDeAgente {

    static final Pattern ID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    /** Subcomandos que não são uma sessão de agente. */
    private static final Set<String> FORA = Set.of(
            "login",
            "logout",
            "mcp",
            "mcp-server",
            "completion",
            "help",
            "apply",
            "debug",
            "app-server",
            "sandbox",
            "features",
            "cloud");

    @Override
    public String tipoFonte() {
        return "CODEX";
    }

    @Override
    public String nomeComando() {
        return "codex";
    }

    @Override
    public Optional<Reconhecido> reconhecer(ProcessoSo p) {
        List<String> args = p.argumentos();
        int indice = -1;
        for (int i = 0; i < Math.min(args.size(), 3); i++) {
            String nome = args.get(i).substring(args.get(i).lastIndexOf('/') + 1);
            if (nome.equals("codex") || nome.equals("codex.js")) {
                indice = i;
                break;
            }
        }
        if (indice < 0) {
            return Optional.empty();
        }
        List<String> resto = args.subList(indice + 1, args.size());
        String subcomando =
                resto.stream().filter(a -> !a.startsWith("-")).findFirst().orElse("");
        if (FORA.contains(subcomando)) {
            return Optional.empty();
        }
        String id = null;
        int resume = resto.indexOf("resume");
        if (resume >= 0) {
            id = resto.stream()
                    .skip(resume + 1)
                    .filter(a -> ID.matcher(a).matches())
                    .findFirst()
                    .orElse(null);
        }
        return Optional.of(new Reconhecido(tipoFonte(), id));
    }
}
