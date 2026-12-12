package br.com.mirante.adaptadores.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.mirante.TestcontainersConfiguration;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@SpringBootTest(
        properties = {
            "mirante.claude-code.transcricoes.ativo=true",
            "mirante.claude-code.transcricoes.intervalo-segundos=3600",
            "mirante.codex.ativo=false",
            "mirante.processos.ativo=false",
            "mirante.retomada.executar=false",
            "spring.docker.compose.enabled=false"
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class LeitorTranscricoesIT {

    @TempDir
    static Path diretorio;

    private final LeitorTranscricoes leitor;
    private final JdbcClient jdbc;

    @Autowired
    LeitorTranscricoesIT(LeitorTranscricoes leitor, JdbcClient jdbc) {
        this.leitor = leitor;
        this.jdbc = jdbc;
    }

    @DynamicPropertySource
    static void diretorio(DynamicPropertyRegistry props) {
        props.add("mirante.claude-code.transcricoes.diretorio", () -> diretorio.toString());
    }

    @Test
    void importaSessaoRetomaLinhaIncompletaEConcluiAgentePorMetadados() throws Exception {
        Path projeto = Files.createDirectories(diretorio.resolve("loja"));
        Path transcricao = projeto.resolve("sessao-exemplo.jsonl");
        String ultimo = """
                {"type":"assistant","uuid":"u4","message":{"id":"m1","usage":{"input_tokens":5,"output_tokens":2},"content":[{"type":"text","text":"Pronto"}]}}
                """.stripTrailing();
        Files.writeString(transcricao, """
                {"type":"user","uuid":"u1","cwd":"/home/ana/projetos/loja","gitBranch":"teste","timestamp":"2026-12-01T10:00:00Z","message":{"content":"Revise os testes"}}
                linha inválida
                {"type":"assistant","uuid":"u2","timestamp":"2026-12-01T10:00:01Z","message":{"id":"m1","usage":{"input_tokens":5,"output_tokens":2},"content":[{"type":"tool_use","id":"tool-1","name":"Agent","input":{"description":"Revise"}}]}}
                {"type":"user","uuid":"u3","timestamp":"2026-12-01T10:00:02Z","message":{"content":[{"type":"tool_result","tool_use_id":"tool-1"}]}}
                {"type":"custom-title","customTitle":"Loja de exemplo"}
                """ + ultimo);
        Path subagentes = Files.createDirectories(projeto.resolve("sessao-exemplo/subagents"));
        Files.writeString(subagentes.resolve("agent-filho.jsonl"), """
                {"type":"assistant","uuid":"f1","agentId":"filho","timestamp":"2026-12-01T10:00:03Z","message":{"content":[{"type":"text","text":"Revisão pronta"}]}}
                """);
        Path meta = subagentes.resolve("agent-filho.meta.json");
        Files.writeString(meta, """
                {"agentType":"revisor","description":"Revise","toolUseId":"tool-1","finished":false}
                """);

        leitor.ler();
        assertThat(jdbc.sql("SELECT titulo FROM sessoes").query(String.class).single())
                .isEqualTo("Loja de exemplo");
        assertThat(jdbc.sql("SELECT id_externo FROM agentes")
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder("principal", "filho");
        conferirSubagente("PENSANDO");

        long antes = totalEventos();
        leitor.ler();
        assertThat(totalEventos()).isEqualTo(antes);

        Files.writeString(transcricao, "\n", StandardOpenOption.APPEND);
        Files.writeString(meta, """
                {"agentType":"revisor","description":"Revise","toolUseId":"tool-1","finished":true}
                """);
        Files.setLastModifiedTime(meta, FileTime.from(Instant.now().plusSeconds(1)));
        leitor.ler();
        conferirSubagente("CONCLUIDO");
        assertThat(totalEventos()).isEqualTo(antes + 2);
        assertThat(jdbc.sql("SELECT tokens_entrada FROM agentes WHERE id_externo = 'principal'")
                        .query(Long.class)
                        .single())
                .isEqualTo(5);
        leitor.ler();
        assertThat(totalEventos()).isEqualTo(antes + 2);
    }

    private void conferirSubagente(String status) {
        assertThat(jdbc.sql("""
                SELECT pai.id_externo AS pai, filho.status FROM agentes filho
                JOIN agentes pai ON pai.id = filho.agente_pai_id WHERE filho.id_externo = 'filho'
                """).query().singleRow())
                .containsEntry("pai", "principal")
                .containsEntry("status", status);
    }

    private long totalEventos() {
        return jdbc.sql("SELECT count(*) FROM eventos").query(Long.class).single();
    }
}
