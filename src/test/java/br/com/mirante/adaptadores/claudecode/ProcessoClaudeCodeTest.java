package br.com.mirante.adaptadores.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mirante.processos.domain.ProcessoSo;
import java.util.List;
import org.junit.jupiter.api.Test;

class ProcessoClaudeCodeTest {

    private static final String ID = "6e67dcbc-11de-4df9-a8c7-8944eb8cf3c2";
    private final ProcessoClaudeCode reconhecedor = new ProcessoClaudeCode();

    private static ProcessoSo processo(String... args) {
        return new ProcessoSo(10, 1, args[0], List.of(args), "/tmp", 0, 0, 0);
    }

    @Test
    void reconheceResumeComIgual() {
        var r = reconhecedor.reconhecer(
                processo("/opt/claude/claude", "--output-format", "stream-json", "--resume=" + ID));
        assertThat(r).get().extracting(x -> x.idSessao()).isEqualTo(ID);
    }

    @Test
    void reconheceSemId() {
        assertThat(reconhecedor.reconhecer(processo("claude")))
                .get()
                .extracting(x -> x.idSessao())
                .isNull();
    }

    @Test
    void ignoraOutrosExecutaveis() {
        assertThat(reconhecedor.reconhecer(processo("/usr/bin/bash", "-c", "claude")))
                .isEmpty();
    }
}
