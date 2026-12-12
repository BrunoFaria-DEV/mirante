package br.com.mirante.retomada.app;

import java.nio.file.Path;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * {@code mirante.retomada.*}. {@code executar=false} só agenda e registra (modo simulação). Os executáveis são
 * procurados no PATH, em {@code caminhosExtras} e nas versões do nvm.
 */
@ConfigurationProperties("mirante.retomada")
record ConfiguracaoRetomada(
        boolean ativo,
        boolean executar,
        long margemMinutos,
        int maxTentativas,
        long ignorarLimitesComMaisDeHoras,
        String instrucao,
        boolean manterAcordado,
        Path diretorioSaidas,
        List<Path> caminhosExtras) {}
