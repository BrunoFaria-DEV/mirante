package br.com.mirante.adaptadores.claudecode;

import br.com.mirante.retomada.domain.ComandoDeRetomada;
import java.util.List;
import org.springframework.stereotype.Component;

/** {@code claude --resume <id> -p "<instrução>"}, na pasta da sessão (modo não interativo). */
@Component
class RetomadaClaudeCode implements ComandoDeRetomada {

    @Override
    public String tipoFonte() {
        return "CLAUDE_CODE";
    }

    @Override
    public String executavel() {
        return "claude";
    }

    @Override
    public List<String> argumentos(String idSessao, String instrucao) {
        return List.of("--resume", idSessao, "-p", instrucao);
    }
}
