package br.com.mirante.adaptadores.codex;

import br.com.mirante.retomada.domain.ComandoDeRetomada;
import java.util.List;
import org.springframework.stereotype.Component;

/** {@code codex exec resume <id> "<instrução>"}, na pasta da sessão. */
@Component
class RetomadaCodex implements ComandoDeRetomada {

    @Override
    public String tipoFonte() {
        return "CODEX";
    }

    @Override
    public String executavel() {
        return "codex";
    }

    @Override
    public List<String> argumentos(String idSessao, String instrucao) {
        return List.of("exec", "resume", idSessao, instrucao);
    }
}
