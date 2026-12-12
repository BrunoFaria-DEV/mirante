package br.com.mirante.adaptadores.codex;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mirante.processos.domain.ProcessoSo;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessoCodexTest {

    private static final String ID = "01a26b9c-6492-76b0-a747-4e7d2fe8af93";
    private final ProcessoCodex reconhecedor = new ProcessoCodex();

    private static ProcessoSo processo(String... args) {
        return new ProcessoSo(10, 1, args[0], List.of(args), "/tmp", 0, 0, 0);
    }

    @Test
    void reconheceExecPeloNode() {
        var r = reconhecedor.reconhecer(
                processo("node", "/lib/node_modules/@openai/codex/bin/codex.js", "exec", "-s", "workspace-write", "-"));
        assertThat(r).isPresent();
        assertThat(r.get().idSessao()).isNull();
    }

    @Test
    void reconheceResumeComId() {
        var r = reconhecedor.reconhecer(processo("/usr/bin/codex", "exec", "resume", ID, "continue"));
        assertThat(r).get().extracting(x -> x.idSessao()).isEqualTo(ID);
    }

    @Test
    void ignoraLogin() {
        assertThat(reconhecedor.reconhecer(processo("codex", "login"))).isEmpty();
    }
}
