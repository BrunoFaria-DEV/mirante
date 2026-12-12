package br.com.mirante.adaptadores.claudecode;

import br.com.mirante.processos.domain.ProcessoSo;
import br.com.mirante.processos.domain.ReconhecedorDeAgente;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** Reconhece o processo do Claude Code: executável {@code claude}, com {@code --resume}/{@code --session-id}. */
@Component
class ProcessoClaudeCode implements ReconhecedorDeAgente {

    private static final Pattern UUID = Pattern.compile("[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    @Override
    public String tipoFonte() {
        return "CLAUDE_CODE";
    }

    @Override
    public String nomeComando() {
        return "claude";
    }

    @Override
    public Optional<Reconhecido> reconhecer(ProcessoSo p) {
        if (!"claude".equals(p.nome())) {
            return Optional.empty();
        }
        return Optional.of(new Reconhecido(tipoFonte(), idSessao(p.argumentos())));
    }

    static String idSessao(List<String> args) {
        for (int i = 0; i < args.size(); i++) {
            String a = args.get(i);
            for (String opcao : List.of("--resume", "-r", "--session-id")) {
                String valor = null;
                if (a.startsWith(opcao + "=")) {
                    valor = a.substring(opcao.length() + 1);
                } else if (a.equals(opcao) && i + 1 < args.size()) {
                    valor = args.get(i + 1);
                }
                if (valor != null && UUID.matcher(valor).matches()) {
                    return valor;
                }
            }
        }
        return null;
    }
}
