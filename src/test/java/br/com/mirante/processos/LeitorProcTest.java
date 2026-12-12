package br.com.mirante.processos;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mirante.processos.app.LeitorProc;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class LeitorProcTest {

    @TempDir
    Path raiz;

    @Test
    void leStatCmdlineECwd() throws IOException {
        Files.createDirectories(raiz.resolve("self"));
        Path p = Files.createDirectories(raiz.resolve("4242"));
        // comm com espaço e parênteses; utime=120, stime=30, starttime=999, rss=2560 páginas
        Files.writeString(
                p.resolve("stat"),
                "4242 (meu (agente) x) S 100 4242 4242 0 -1 0 0 0 0 0 120 30 0 0 20 0 1 0 999 0 2560 0");
        Files.write(p.resolve("cmdline"), "codex\0exec\0resume\0".getBytes());
        Files.createSymbolicLink(p.resolve("cwd"), raiz);
        Files.createDirectories(raiz.resolve("naoepid"));

        var leitor = new LeitorProc(raiz);
        assertThat(leitor.disponivel()).isTrue();
        var lista = leitor.listar();
        assertThat(lista).hasSize(1);
        var proc = lista.getFirst();
        assertThat(proc.pid()).isEqualTo(4242);
        assertThat(proc.ppid()).isEqualTo(100);
        assertThat(proc.ticksCpu()).isEqualTo(150);
        assertThat(proc.memoriaKb()).isEqualTo(10240);
        assertThat(proc.argumentos()).containsExactly("codex", "exec", "resume");
        assertThat(proc.nome()).isEqualTo("codex");
        assertThat(proc.diretorio()).isEqualTo(raiz.toString());
    }
}
