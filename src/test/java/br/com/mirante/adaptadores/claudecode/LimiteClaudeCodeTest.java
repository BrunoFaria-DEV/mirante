package br.com.mirante.adaptadores.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class LimiteClaudeCodeTest {

    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private static final Instant AGORA = Instant.parse("2026-12-12T18:00:00Z"); // 15:00 em São Paulo

    @Test
    void reconheceMensagensDeLimite() {
        assertThat(LimiteClaudeCode.ehLimite(null, "You've hit your limit · resets 6pm"))
                .isTrue();
        assertThat(LimiteClaudeCode.ehLimite("rate_limit", null)).isTrue();
        assertThat(LimiteClaudeCode.ehLimite(null, "Overloaded")).isFalse();
    }

    @Test
    void horarioComFusoInformado() {
        assertThat(LimiteClaudeCode.retomarEm("You've hit your limit · resets 6pm (America/Sao_Paulo)", AGORA, FUSO))
                .isEqualTo(Instant.parse("2026-12-12T21:00:00Z"));
    }

    @Test
    void horarioComMinutosNoFusoPadrao() {
        assertThat(LimiteClaudeCode.retomarEm("limit reached, resets 6:30pm", AGORA, FUSO))
                .isEqualTo(Instant.parse("2026-12-12T21:30:00Z"));
    }

    @Test
    void formatoComEpoch() {
        assertThat(LimiteClaudeCode.retomarEm("Claude AI usage limit reached|1797112800", AGORA, FUSO))
                .isEqualTo(Instant.ofEpochSecond(1797112800));
    }
}
