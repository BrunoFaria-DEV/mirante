package br.com.mirante.retomada;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.mirante.TestcontainersConfiguration;
import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import br.com.mirante.ingestao.domain.TipoFonte;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        properties = {
            "mirante.claude-code.transcricoes.ativo=false",
            "mirante.codex.ativo=false",
            "mirante.processos.ativo=false",
            "mirante.retomada.executar=false",
            "mirante.retomada.intervalo-segundos=3600",
            "spring.docker.compose.enabled=false"
        })
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@WithMockUser(authorities = {"SESSAO_VER", "RETOMADA_GERENCIAR", "PROCESSO_VER"})
class RetomadaIT {

    @TempDir
    static Path pasta;

    private final MockMvc mvc;
    private final FonteRepository fontes;
    private final JdbcClient jdbc;
    private String token;

    @Autowired
    RetomadaIT(MockMvc mvc, FonteRepository fontes, JdbcClient jdbc) {
        this.mvc = mvc;
        this.fontes = fontes;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void fonte() {
        // Instalação feita (senão as telas vão para o primeiro acesso). Contexto próprio: não afeta outros testes.
        if (jdbc.sql("SELECT count(*) FROM usuarios").query(Long.class).single() == 0) {
            jdbc.sql("""
                    INSERT INTO usuarios (nome, email, senha_hash, perfil_id)
                    SELECT 'Admin de teste', 'admin@example.invalid', 'x', id FROM perfis WHERE nome = 'Administrador'""").update();
        }
        Fonte fonte =
                fontes.findByNome("Codex de teste").orElseGet(() -> new Fonte("Codex de teste", TipoFonte.CODEX, null));
        token = fonte.gerarToken();
        fontes.save(fonte);
    }

    private void enviar(String sessao, Instant quando, Instant retomarEm) throws Exception {
        String json = """
                {"eventos":[
                 {"tipo":"FERRAMENTA_INICIO","sessao":"%1$s","chave":"ferramenta:c1:inicio","ocorridoEm":"%2$s",
                  "ferramenta":"shell","resumo":"mvn test","diretorio":"%4$s"},
                 {"tipo":"LIMITE_USO","sessao":"%1$s","chave":"codex:limite:t1","ocorridoEm":"%3$s",
                  "resumo":"You've hit your usage limit","dados":{"retomarEm":"%5$s"}}]}""".formatted(sessao, quando.minusSeconds(30), quando, pasta.toString(), retomarEm);
        mvc.perform(post("/api/ingestao/eventos")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isAccepted());
    }

    private UUID publicId(String sessao) {
        return jdbc.sql("SELECT public_id FROM sessoes WHERE id_externo = ?")
                .param(sessao)
                .query(UUID.class)
                .single();
    }

    private String situacao(String sessao) {
        return jdbc.sql("""
                        SELECT r.status FROM retomadas r JOIN sessoes s ON s.id = r.sessao_id
                        WHERE s.id_externo = ? ORDER BY r.id DESC LIMIT 1""").param(sessao).query(String.class).optional().orElse(null);
    }

    @Test
    void limiteAgendaRetomadaQueRodaEmSimulacao() throws Exception {
        String sessao = UUID.randomUUID().toString();
        Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        Instant volta = agora.plus(Duration.ofHours(1));
        enviar(sessao, agora, volta);

        assertThat(situacao(sessao)).isEqualTo("AGUARDANDO");
        Instant retomarEm = jdbc.sql("""
                        SELECT r.retomar_em FROM retomadas r JOIN sessoes s ON s.id = r.sessao_id
                        WHERE s.id_externo = ?""")
                .param(sessao)
                .query(java.sql.Timestamp.class)
                .single()
                .toInstant();
        assertThat(retomarEm).isEqualTo(volta.plus(Duration.ofMinutes(10)));
        assertThat(jdbc.sql("SELECT status FROM sessoes WHERE id_externo = ?")
                        .param(sessao)
                        .query(String.class)
                        .single())
                .isEqualTo("AGUARDANDO_COTA");

        UUID id = publicId(sessao);
        mvc.perform(get("/sessoes/{id}/mapa/dados", id))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mapa.nos.length()").value(2))
                .andExpect(jsonPath("$.mapa.ligacoes[0].de").value("maquina"))
                .andExpect(jsonPath("$.mapa.ligacoes[0].caixas[?(@.tipo == 'retomada')].dados.status")
                        .value("AGUARDANDO"))
                .andExpect(jsonPath("$.mapa.ligacoes[0].caixas[?(@.tipo == 'scripts')].dados.total")
                        .value(1));

        mvc.perform(post("/sessoes/{id}/retomada/agora", id).with(csrf())).andExpect(status().isNoContent());
        assertThat(situacao(sessao)).isEqualTo("CANCELADA");
        String comando = jdbc.sql("""
                        SELECT r.comando FROM retomadas r JOIN sessoes s ON s.id = r.sessao_id WHERE s.id_externo = ?""").param(sessao).query(String.class).single();
        assertThat(comando).startsWith("codex exec resume " + sessao + " \"A cota");
    }

    @Test
    void limiteAntigoNaoAgenda() throws Exception {
        String sessao = UUID.randomUUID().toString();
        Instant antes = Instant.now().minus(Duration.ofDays(2)).truncatedTo(ChronoUnit.SECONDS);
        enviar(sessao, antes, antes.plus(Duration.ofHours(1)));
        assertThat(situacao(sessao)).isNull();
    }

    @Test
    void desligarCancelaAguardando() throws Exception {
        String sessao = UUID.randomUUID().toString();
        Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        enviar(sessao, agora, agora.plus(Duration.ofHours(2)));
        UUID id = publicId(sessao);
        mvc.perform(post("/sessoes/{id}/retomada/ativa", id)
                        .param("ativa", "false")
                        .with(csrf()))
                .andExpect(status().isNoContent());
        assertThat(situacao(sessao)).isEqualTo("CANCELADA");
        assertThat(jdbc.sql("SELECT retomada_ativa FROM sessoes WHERE id_externo = ?")
                        .param(sessao)
                        .query(Boolean.class)
                        .single())
                .isFalse();
    }

    @Test
    @WithMockUser(authorities = "SESSAO_VER")
    void semPermissaoNaoGerencia() throws Exception {
        String sessao = UUID.randomUUID().toString();
        Instant agora = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        enviar(sessao, agora, agora.plus(Duration.ofHours(2)));
        mvc.perform(post("/sessoes/{id}/retomada/cancelar", publicId(sessao)).with(csrf()))
                .andExpect(status().isForbidden());
    }
}
