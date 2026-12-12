package br.com.mirante.adaptadores.claudecode;

import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reconhece a mensagem de limite de uso do Claude Code e extrai quando a cota volta. Formatos conhecidos:
 * {@code "Claude AI usage limit reached|1750000000"} e {@code "You've hit your limit · resets 6pm (America/Sao_Paulo)"}.
 */
final class LimiteClaudeCode {

    private static final Pattern LIMITE = Pattern.compile(
            "usage limit|hit your (usage )?limit|limit reached|limite de uso", Pattern.CASE_INSENSITIVE);
    private static final Pattern EPOCH = Pattern.compile("\\|(\\d{10})\\b");
    private static final Pattern RESETS = Pattern.compile(
            "resets?\\s+(?:at\\s+)?(\\d{1,2})(?::(\\d{2}))?\\s*([ap]m)?(?:\\s*\\(([^)]+)\\))?",
            Pattern.CASE_INSENSITIVE);

    private LimiteClaudeCode() {}

    static boolean ehLimite(String erro, String texto) {
        return "rate_limit".equals(erro)
                || (texto != null && LIMITE.matcher(texto).find());
    }

    static Instant retomarEm(String texto, Instant agora, ZoneId fusoPadrao) {
        if (texto == null) {
            return null;
        }
        Matcher epoch = EPOCH.matcher(texto);
        if (epoch.find()) {
            return Instant.ofEpochSecond(Long.parseLong(epoch.group(1)));
        }
        Matcher m = RESETS.matcher(texto);
        if (!m.find()) {
            return null;
        }
        try {
            int hora = Integer.parseInt(m.group(1));
            int minuto = m.group(2) == null ? 0 : Integer.parseInt(m.group(2));
            String periodo = m.group(3) == null ? null : m.group(3).toLowerCase(Locale.ROOT);
            if ("pm".equals(periodo) && hora < 12) {
                hora += 12;
            } else if ("am".equals(periodo) && hora == 12) {
                hora = 0;
            }
            ZoneId fuso = m.group(4) == null ? fusoPadrao : ZoneId.of(m.group(4).strip());
            Instant candidato = agora.atZone(fuso)
                    .toLocalDate()
                    .atTime(LocalTime.of(hora, minuto))
                    .atZone(fuso)
                    .toInstant();
            return candidato.isBefore(agora) ? candidato.plus(Duration.ofDays(1)) : candidato;
        } catch (DateTimeException | NumberFormatException e) {
            return null;
        }
    }
}
