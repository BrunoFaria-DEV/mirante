package br.com.mirante.shared.web;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

/**
 * Lê o manifest.json gerado pelo Vite e resolve os arquivos com hash de cada entrada.
 * Nos templates: {@code ${@vite.js('site')}} e {@code ${@vite.css('site')}}.
 * Em dev o manifest é relido do disco a cada página (funciona com o {@code npm run dev}).
 */
@Component("vite")
public class ViteManifest {

    private static final String BASE = "/dist/";
    private static final String MANIFEST = "static/dist/.vite/manifest.json";
    private static final Path DEV_MANIFEST = Path.of("src/main/resources", MANIFEST);

    record Chunk(String file, String name, Boolean isEntry, List<String> imports, List<String> css) {}

    private final ObjectMapper mapper;
    private final boolean dev;
    private volatile Map<String, Chunk> cached;

    public ViteManifest(ObjectMapper mapper, Environment env) {
        this.mapper = mapper;
        this.dev = env.acceptsProfiles(Profiles.of("dev")) && Files.exists(DEV_MANIFEST);
    }

    public String js(String entry) {
        return BASE + entry(entry).file();
    }

    /** CSS da entrada e dos chunks importados (vendor primeiro). */
    public List<String> css(String entry) {
        Map<String, Chunk> manifest = manifest();
        Set<String> files = new LinkedHashSet<>();
        collectCss(manifest, keyOf(entry), files, new LinkedHashSet<>());
        return files.stream().map(f -> BASE + f).toList();
    }

    /** Chunks JS importados, para {@code <link rel="modulepreload">}. */
    public List<String> preloads(String entry) {
        Map<String, Chunk> manifest = manifest();
        List<String> files = new ArrayList<>();
        for (String imp : nullSafe(entry(entry).imports())) {
            files.add(BASE + manifest.get(imp).file());
        }
        return files;
    }

    private void collectCss(Map<String, Chunk> manifest, String key, Set<String> out, Set<String> seen) {
        if (!seen.add(key)) {
            return;
        }
        Chunk chunk = manifest.get(key);
        for (String imp : nullSafe(chunk.imports())) {
            collectCss(manifest, imp, out, seen);
        }
        out.addAll(nullSafe(chunk.css()));
    }

    private Chunk entry(String name) {
        return manifest().get(keyOf(name));
    }

    private String keyOf(String name) {
        return manifest().entrySet().stream()
                .filter(e -> Boolean.TRUE.equals(e.getValue().isEntry())
                        && name.equals(e.getValue().name()))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Entrada Vite '" + name + "' não encontrada. Rode `npm run build` em frontend/."));
    }

    private Map<String, Chunk> manifest() {
        if (dev) {
            return read();
        }
        Map<String, Chunk> m = cached;
        if (m == null) {
            cached = m = read();
        }
        return m;
    }

    private Map<String, Chunk> read() {
        try (InputStream in =
                dev ? Files.newInputStream(DEV_MANIFEST) : new ClassPathResource(MANIFEST).getInputStream()) {
            return mapper.readValue(in, new TypeReference<Map<String, Chunk>>() {});
        } catch (IOException e) {
            throw new UncheckedIOException("Manifest do Vite não encontrado. Rode `npm run build` em frontend/.", e);
        }
    }

    private static List<String> nullSafe(List<String> list) {
        return list == null ? List.of() : list;
    }
}
