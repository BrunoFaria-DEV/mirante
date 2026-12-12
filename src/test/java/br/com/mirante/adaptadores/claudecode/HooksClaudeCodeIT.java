package br.com.mirante.adaptadores.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.com.mirante.TestcontainersConfiguration;
import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import br.com.mirante.ingestao.domain.TipoFonte;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "mirante.claude-code.transcricoes.ativo=false",
            "mirante.codex.ativo=false",
            "mirante.processos.ativo=false",
            "mirante.retomada.executar=false",
            "spring.docker.compose.enabled=false"
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class HooksClaudeCodeIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final FonteRepository fontes;

    @Autowired
    HooksClaudeCodeIT(MockMvc mvc, JdbcClient jdbc, FonteRepository fontes) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.fontes = fontes;
    }

    @Test
    void atualizaStatusESalvaSubagenteFilho() throws Exception {
        Fonte fonte = new Fonte("Hooks de teste", TipoFonte.CLAUDE_CODE, null);
        String token = fonte.gerarToken();
        long fonteId = fontes.save(fonte).getId();

        enviar(token, "SessionStart", ",\"source\":\"startup\"");
        conferirStatus(fonteId, "OCIOSO", "OCIOSA");
        enviar(token, "UserPromptSubmit", ",\"prompt\":\"Execute os testes\"");
        conferirStatus(fonteId, "PENSANDO", "ATIVA");
        enviar(token, "PreToolUse", ",\"tool_use_id\":\"tool-1\",\"tool_name\":\"Bash\"");
        conferirStatus(fonteId, "EXECUTANDO", "ATIVA");
        enviar(token, "Notification", ",\"message\":\"Confirme a execução\"");
        conferirStatus(fonteId, "AGUARDANDO", "AGUARDANDO");
        enviar(token, "PostToolUse", ",\"tool_use_id\":\"tool-1\",\"tool_name\":\"Bash\"");
        conferirStatus(fonteId, "PENSANDO", "ATIVA");
        enviar(token, "Stop", "");
        conferirStatus(fonteId, "OCIOSO", "OCIOSA");
        enviar(token, "SessionEnd", ",\"reason\":\"exit\"");
        conferirStatus(fonteId, "CONCLUIDO", "ENCERRADA");

        enviar(token, "SubagentStart", ",\"agent_id\":\"filho\",\"agent_type\":\"revisor\"");
        assertThat(jdbc.sql("""
                SELECT pai.id_externo FROM agentes filho
                JOIN agentes pai ON pai.id = filho.agente_pai_id
                JOIN sessoes s ON s.id = filho.sessao_id
                WHERE s.fonte_id = ? AND filho.id_externo = 'filho'
                """).param(fonteId).query(String.class).single()).isEqualTo("principal");
    }

    private void enviar(String token, String hook, String campos) throws Exception {
        mvc.perform(post("/api/adaptadores/claude-code/hooks")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"session_id":"sessao-hooks","cwd":"/home/ana/projetos/loja","hook_event_name":"%s"%s}
                                """.formatted(hook, campos)))
                .andExpect(status().isAccepted());
    }

    private void conferirStatus(long fonteId, String agente, String sessao) {
        assertThat(jdbc.sql("""
                SELECT a.status AS agente, s.status AS sessao FROM sessoes s
                JOIN agentes a ON a.sessao_id = s.id
                WHERE s.fonte_id = ? AND s.id_externo = 'sessao-hooks' AND a.id_externo = 'principal'
                """).param(fonteId).query().singleRow())
                .containsEntry("agente", agente)
                .containsEntry("sessao", sessao);
    }
}
