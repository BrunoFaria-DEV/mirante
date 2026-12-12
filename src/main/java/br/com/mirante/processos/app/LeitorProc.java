package br.com.mirante.processos.app;

import br.com.mirante.processos.domain.ProcessoSo;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Lê processos do Linux em {@code /proc} (sem dependências). A raiz é parâmetro para os testes usarem uma pasta falsa.
 */
public class LeitorProc {

    static final long TICKS_POR_SEGUNDO = 100;
    private static final long KB_POR_PAGINA = 4;

    private final Path raiz;

    public LeitorProc(Path raiz) {
        this.raiz = raiz;
    }

    public boolean disponivel() {
        return Files.isDirectory(raiz) && Files.exists(raiz.resolve("self"));
    }

    public List<ProcessoSo> listar() {
        List<ProcessoSo> lista = new ArrayList<>();
        try (Stream<Path> pastas = Files.list(raiz)) {
            pastas.filter(p -> p.getFileName().toString().chars().allMatch(Character::isDigit))
                    .forEach(p -> ler(p).ifPresent(lista::add));
        } catch (IOException e) {
            return List.of();
        }
        return lista;
    }

    /** Caminhos dos arquivos abertos pelo processo (vazio se não houver permissão). */
    public List<String> arquivosAbertos(long pid) {
        Path fd = raiz.resolve(Long.toString(pid)).resolve("fd");
        List<String> arquivos = new ArrayList<>();
        try (Stream<Path> links = Files.list(fd)) {
            links.forEach(l -> {
                try {
                    arquivos.add(Files.readSymbolicLink(l).toString());
                } catch (IOException | UnsupportedOperationException e) {
                    // descritor fechado no meio da leitura
                }
            });
        } catch (IOException e) {
            return List.of();
        }
        return arquivos;
    }

    Optional<ProcessoSo> ler(Path pasta) {
        try {
            long pid = Long.parseLong(pasta.getFileName().toString());
            String stat = Files.readString(pasta.resolve("stat"), StandardCharsets.UTF_8);
            int fim = stat.lastIndexOf(')');
            if (fim < 0) {
                return Optional.empty();
            }
            String[] campos = stat.substring(fim + 2).trim().split("\\s+");
            long ppid = Long.parseLong(campos[1]);
            long ticks = Long.parseLong(campos[11]) + Long.parseLong(campos[12]);
            long inicio = Long.parseLong(campos[19]);
            long memoria = Long.parseLong(campos[21]) * KB_POR_PAGINA;
            byte[] bruto = Files.readAllBytes(pasta.resolve("cmdline"));
            List<String> argumentos = bruto.length == 0
                    ? List.of()
                    : Arrays.stream(new String(bruto, StandardCharsets.UTF_8).split("\0"))
                            .filter(a -> !a.isEmpty())
                            .toList();
            String executavel =
                    argumentos.isEmpty() ? stat.substring(stat.indexOf('(') + 1, fim) : argumentos.getFirst();
            String diretorio = null;
            try {
                diretorio = Files.readSymbolicLink(pasta.resolve("cwd")).toString();
            } catch (IOException | UnsupportedOperationException e) {
                // sem permissão: processo de outro usuário
            }
            return Optional.of(new ProcessoSo(pid, ppid, executavel, argumentos, diretorio, ticks, memoria, inicio));
        } catch (IOException | RuntimeException e) {
            // processo terminou durante a leitura
            return Optional.empty();
        }
    }
}
