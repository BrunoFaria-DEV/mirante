package br.com.mirante.retomada.app;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.springframework.stereotype.Component;

/**
 * Executa um comando local a partir de uma lista de argumentos (nunca por shell), na pasta indicada, com a saída num
 * arquivo. Avisa o término pelo callback com o código de saída e o final da saída.
 */
@Component
class ExecutorLocal {

    record Execucao(long pid, Path saida, List<String> comando) {}

    private final ConfiguracaoRetomada config;

    ExecutorLocal(ConfiguracaoRetomada config) {
        this.config = config;
    }

    /** Caminho absoluto do executável, se encontrado. */
    Optional<Path> localizar(String nome) {
        Set<Path> pastas = new LinkedHashSet<>();
        String path = System.getenv("PATH");
        if (path != null) {
            for (String p : path.split(java.io.File.pathSeparator)) {
                if (!p.isBlank()) {
                    pastas.add(Path.of(p));
                }
            }
        }
        if (config.caminhosExtras() != null) {
            pastas.addAll(config.caminhosExtras());
        }
        Path nvm = Path.of(System.getProperty("user.home"), ".nvm", "versions", "node");
        if (Files.isDirectory(nvm)) {
            try (Stream<Path> versoes = Files.list(nvm)) {
                versoes.sorted(Comparator.reverseOrder()).forEach(v -> pastas.add(v.resolve("bin")));
            } catch (IOException e) {
                // sem nvm legível
            }
        }
        return pastas.stream()
                .map(p -> p.resolve(nome))
                .filter(p -> Files.isRegularFile(p) && Files.isExecutable(p))
                .findFirst();
    }

    Execucao iniciar(
            Path executavel,
            List<String> argumentos,
            Path diretorio,
            String nomeSaida,
            BiConsumer<Integer, String> aoTerminar)
            throws IOException {
        Files.createDirectories(config.diretorioSaidas());
        Path saida = config.diretorioSaidas().resolve(nomeSaida + ".log");
        List<String> comando = new ArrayList<>();
        comando.add(executavel.toString());
        comando.addAll(argumentos);
        ProcessBuilder pb = new ProcessBuilder(comando)
                .directory(diretorio.toFile())
                .redirectErrorStream(true)
                .redirectOutput(saida.toFile())
                .redirectInput(ProcessBuilder.Redirect.from(Path.of("/dev/null").toFile()));
        // Scripts com "#!/usr/bin/env node" precisam do node da mesma instalação.
        String pastaExecutavel = executavel.toAbsolutePath().getParent().toString();
        pb.environment().merge("PATH", pastaExecutavel, (atual, novo) -> novo + java.io.File.pathSeparator + atual);
        Process processo = pb.start();
        processo.onExit().thenAccept(p -> aoTerminar.accept(p.exitValue(), finalDe(saida, 3500)));
        return new Execucao(processo.pid(), saida, comando);
    }

    static String finalDe(Path arquivo, int maximo) {
        try (RandomAccessFile f = new RandomAccessFile(arquivo.toFile(), "r")) {
            long inicio = Math.max(0, f.length() - maximo);
            f.seek(inicio);
            byte[] bytes = new byte[(int) (f.length() - inicio)];
            f.readFully(bytes);
            return new String(bytes, StandardCharsets.UTF_8).strip();
        } catch (IOException e) {
            return null;
        }
    }
}
