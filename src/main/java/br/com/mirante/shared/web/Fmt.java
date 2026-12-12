package br.com.mirante.shared.web;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/** Formatação para as telas: {@code ${@fmt.dataHora(x)}}, {@code ${@fmt.relativo(x)}}. */
@Component("fmt")
public class Fmt {

    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm:ss");
    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final ZoneId fuso;

    public Fmt(Fuso fuso) {
        this.fuso = fuso.zona();
    }

    public String dataHora(Instant instante) {
        return instante == null ? "" : DATA_HORA.format(instante.atZone(fuso));
    }

    public String hora(Instant instante) {
        return instante == null ? "" : HORA.format(instante.atZone(fuso));
    }

    /** "agora", "há 5 min", "há 2 h", "há 3 dias". */
    public String relativo(Instant instante) {
        if (instante == null) {
            return "";
        }
        long s = Math.max(0, Duration.between(instante, Instant.now()).toSeconds());
        if (s < 60) return "agora";
        if (s < 3600) return "há " + (s / 60) + " min";
        if (s < 86400) return "há " + (s / 3600) + " h";
        return "há " + (s / 86400) + (s / 86400 == 1 ? " dia" : " dias");
    }

    public String duracao(Instant inicio, Instant fim) {
        if (inicio == null) {
            return "";
        }
        long s = Duration.between(inicio, fim == null ? Instant.now() : fim).toSeconds();
        if (s < 60) return s + " s";
        if (s < 3600) return (s / 60) + " min";
        return (s / 3600) + " h " + ((s % 3600) / 60) + " min";
    }

    public String numero(long n) {
        return String.format(java.util.Locale.forLanguageTag("pt-BR"), "%,d", n);
    }

    /** Fuso usado para exibir datas (mirante.fuso-horario). */
    @ConfigurationProperties("mirante")
    public record Fuso(String fusoHorario) {
        public ZoneId zona() {
            return ZoneId.of(fusoHorario == null ? "America/Sao_Paulo" : fusoHorario);
        }
    }
}
