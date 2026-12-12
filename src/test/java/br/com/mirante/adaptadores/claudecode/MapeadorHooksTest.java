package br.com.mirante.adaptadores.claudecode;

import static br.com.mirante.ingestao.domain.TipoEvento.*;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.mirante.ingestao.domain.EventoNormalizado;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class MapeadorHooksTest {

    private final JsonMapper json = new JsonMapper();

    @Test
    void normalizaPromptComHashDoTextoSemEspacosNasPontas() {
        EventoNormalizado evento =
                hook("UserPromptSubmit", ",\"prompt\":\" abc \"").getFirst();
        assertThat(evento.tipo()).isEqualTo(PROMPT);
        assertThat(evento.chave()).isEqualTo("prompt:ba7816bf8f01cfea414140de5dae2223");
        assertThat(evento.resumo()).isEqualTo(" abc ");
        assertThat(evento.diretorio()).isEqualTo("/home/ana/projetos/loja");
    }

    @Test
    void ferramentaPreservaIdDoAgenteEChaveDaChamada() {
        String campos = ",\"agent_id\":\"agente-1\",\"tool_use_id\":\"tool-1\",\"tool_name\":\"Bash\"";
        var inicio = hook("PreToolUse", campos + ",\"tool_input\":{\"command\":\"pwd\"}")
                .getFirst();
        assertThat(inicio.tipo()).isEqualTo(FERRAMENTA_INICIO);
        assertThat(inicio.agente()).isEqualTo("agente-1");
        assertThat(inicio.chave()).isEqualTo("ferramenta:tool-1:inicio");
        assertThat(inicio.resumo()).isEqualTo("pwd");
        var falha =
                hook("PostToolUseFailure", campos + ",\"error\":\"sem acesso\"").getFirst();
        assertThat(falha.tipo()).isEqualTo(FERRAMENTA_FIM);
        assertThat(falha.chave())
                .isEqualTo(hook("PostToolUse", campos).getFirst().chave());
        assertThat(falha.dados()).containsEntry("erro", true);
        assertThat(falha.resumo()).isEqualTo("falhou: sem acesso");
    }

    @Test
    void distingueNotificacoesEIgnoraHooksSemMapeamento() {
        assertThat(hook("Notification", ",\"notification_type\":\"idle_prompt\"")
                        .getFirst()
                        .tipo())
                .isEqualTo(OCIOSO);
        assertThat(hook("Notification", ",\"message\":\"Waiting for your input\"")
                        .getFirst()
                        .tipo())
                .isEqualTo(OCIOSO);
        assertThat(hook("Notification", ",\"message\":\"Confirme\"").getFirst().tipo())
                .isEqualTo(AGUARDANDO);
        assertThat(hook("SubagentStop", "")).isEmpty();
        assertThat(hook("Outro", "")).isEmpty();
    }

    private List<EventoNormalizado> hook(String nome, String campos) {
        return MapeadorHooks.mapear(json.readTree("""
                {"session_id":"sessao-1","cwd":"/home/ana/projetos/loja","hook_event_name":"%s"%s}
                """.formatted(nome, campos)), Instant.EPOCH);
    }
}
