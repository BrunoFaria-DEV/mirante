package br.com.mirante.adaptadores.claudecode;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("mirante.claude-code.transcricoes")
record ConfiguracaoTranscricoes(
        boolean ativo, Path diretorio, long intervaloSegundos, int importarDias, String fonte) {}
