package br.com.mirante.retomada.app;

import jakarta.annotation.PreDestroy;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * Enquanto houver retomada aguardando, impede que o computador suspenda por inatividade ({@code systemd-inhibit}).
 * Fechar a tampa continua suspendendo, conforme a configuração do sistema.
 */
@Component
class ManterAcordado {

    private static final Logger log = LoggerFactory.getLogger(ManterAcordado.class);
    private static final Path INIBIDOR = Path.of("/usr/bin/systemd-inhibit");
    private Process inibidor;

    synchronized void definir(boolean acordado) {
        boolean ligado = inibidor != null && inibidor.isAlive();
        if (acordado == ligado) {
            return;
        }
        if (!acordado) {
            inibidor.destroy();
            inibidor = null;
            return;
        }
        if (!Files.isExecutable(INIBIDOR)) {
            return;
        }
        try {
            inibidor = new ProcessBuilder(
                            INIBIDOR.toString(),
                            "--what=sleep:idle",
                            "--who=Mirante",
                            "--why=Aguardando a cota voltar para retomar agentes",
                            "--mode=block",
                            "sleep",
                            "infinity")
                    .redirectErrorStream(true)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            log.warn("Não foi possível impedir a suspensão do computador", e);
        }
    }

    @PreDestroy
    void encerrar() {
        definir(false);
    }
}
