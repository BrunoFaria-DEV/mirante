package br.com.mirante.processos.app;

import java.nio.file.Path;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** {@code mirante.processos.*}: leitura de CPU/memória dos agentes. */
@ConfigurationProperties("mirante.processos")
record ConfiguracaoProcessos(
        boolean ativo, Path raiz, long intervaloSegundos, long gravarACadaSegundos, int horasDeRetencao) {}
