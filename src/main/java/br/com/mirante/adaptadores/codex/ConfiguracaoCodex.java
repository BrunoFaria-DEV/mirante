package br.com.mirante.adaptadores.codex;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code mirante.codex.*}: onde estão as sessões do Codex CLI e como lê-las. */
@ConfigurationProperties("mirante.codex")
record ConfiguracaoCodex(boolean ativo, Path diretorio, long intervaloSegundos, int importarDias, String fonte) {}
