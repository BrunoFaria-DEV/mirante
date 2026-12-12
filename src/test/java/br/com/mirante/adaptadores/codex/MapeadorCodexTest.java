package br.com.mirante.adaptadores.codex;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mirante.ingestao.domain.EventoNormalizado;
import br.com.mirante.ingestao.domain.TipoEvento;
import java.time.Instant;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class MapeadorCodexTest {

    private static final String SESSAO = "01a26b9c-6492-76b0-a747-4e7d2fe8af93";
    private static final ZoneId FUSO = ZoneId.of("America/Sao_Paulo");
    private final JsonMapper json = JsonMapper.builder().build();
    private final MapeadorCodex.Estado estado = new MapeadorCodex.Estado();

    private MapeadorCodex.Resultado mapear(String linha) {
        JsonNode no = json.readTree(linha);
        return MapeadorCodex.mapear(no, estado, SESSAO, FUSO);
    }

    @Test
    void inicioDaSessaoTrazDiretorio() {
        var r = mapear("""
                {"timestamp":"2026-12-12T18:55:42.236Z","type":"session_meta","payload":{"id":"%s",
                 "cwd":"/projetos/exemplo","originator":"codex_exec","source":"exec","cli_version":"0.167.0"}}""".formatted(SESSAO));
        EventoNormalizado e = r.eventos().getFirst();
        assertThat(e.tipo()).isEqualTo(TipoEvento.SESSAO_INICIO);
        assertThat(e.sessao()).isEqualTo(SESSAO);
        assertThat(e.diretorio()).isEqualTo("/projetos/exemplo");
    }

    @Test
    void comandoViraInicioEFimDeFerramenta() {
        var r = mapear("""
                {"timestamp":"2026-12-12T19:00:10Z","type":"event_msg","payload":{"type":"item_completed",
                 "item":{"type":"CommandExecution","id":"exec-1","process_id":"7093",
                 "command":["/bin/bash","-lc","mvn test"],"parsed_cmd":[{"type":"unknown","cmd":"mvn test"}],
                 "exit_code":1,"duration":{"secs":4,"nanos":0}}}}""");
        assertThat(r.eventos())
                .extracting(EventoNormalizado::tipo)
                .containsExactly(TipoEvento.FERRAMENTA_INICIO, TipoEvento.FERRAMENTA_FIM);
        assertThat(r.eventos().get(0).ocorridoEm()).isEqualTo(Instant.parse("2026-12-12T19:00:06Z"));
        assertThat(r.eventos().get(0).chave()).isEqualTo("ferramenta:exec-1:inicio");
        assertThat(r.eventos().get(1).resumo()).isEqualTo("falhou (1): mvn test");
    }

    @Test
    void contagemDeTokensTrazCotas() {
        var r = mapear("""
                {"timestamp":"2026-12-12T19:01:00Z","type":"event_msg","payload":{"type":"token_count",
                 "info":{"total_token_usage":{"input_tokens":1000,"cached_input_tokens":400,"output_tokens":50}},
                 "rate_limits":{"limit_id":"codex","primary":{"used_percent":54.0,"window_minutes":300,
                 "resets_at":1797112800},"secondary":{"used_percent":20.0,"window_minutes":10080,"resets_at":1797400000}}}}""");
        assertThat(r.cotas()).hasSize(2);
        assertThat(r.cotas().getFirst().limite()).isEqualTo("codex:primary");
        assertThat(r.cotas().getFirst().percentual()).isEqualTo(54.0);
        assertThat(r.eventos().getFirst().tokensEntrada()).isEqualTo(600);
        assertThat(r.eventos().getFirst().tokensSaida()).isEqualTo(50);
    }

    @Test
    void limiteDeUsoTrazHorarioDeRetorno() {
        var r = mapear("""
                {"timestamp":"2026-12-12T18:15:00Z","type":"event_msg","payload":{"type":"task_complete",
                 "turn_id":"t1","error":{"message":"You’ve hit your usage limit. ... try again at 6:05 PM.",
                 "codex_error_info":"usage_limit_exceeded"}}}""");
        EventoNormalizado e = r.eventos().getFirst();
        assertThat(e.tipo()).isEqualTo(TipoEvento.LIMITE_USO);
        // 6:05 PM em São Paulo (UTC-3) = 21:05Z do mesmo dia
        assertThat(e.dados()).containsEntry("retomarEm", "2026-12-12T21:05:00Z");
    }

    @Test
    void horaJaPassadaViraDiaSeguinte() {
        Instant agora = Instant.parse("2026-12-12T23:00:00Z"); // 20:00 em São Paulo
        assertThat(MapeadorCodex.horaDeRetorno("try again at 6:05 PM.", agora, FUSO))
                .isEqualTo(Instant.parse("2026-12-13T21:05:00Z"));
    }

    @Test
    void idDaSessaoPeloNomeDoArquivo() {
        assertThat(LeitorCodex.sessaoDoArquivo("rollout-2026-12-12T14-55-42-" + SESSAO + ".jsonl"))
                .isEqualTo(SESSAO);
    }
}
