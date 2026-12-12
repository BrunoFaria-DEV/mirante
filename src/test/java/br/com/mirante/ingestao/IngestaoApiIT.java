package br.com.mirante.ingestao;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import br.com.mirante.TestcontainersConfiguration;
import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import br.com.mirante.ingestao.domain.TipoFonte;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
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
class IngestaoApiIT {

    private static final String ROTA = "/api/ingestao/eventos";
    private static final String EVENTO = """
            {"eventos":[{"tipo":"PROMPT","sessao":"sessao-exemplo","chave":"prompt:1",
             "ocorridoEm":"2026-12-01T10:00:00Z","resumo":"Revise os testes"}]}
            """;

    private final MockMvc mvc;
    private final FonteRepository fontes;
    private String token;

    @Autowired
    IngestaoApiIT(MockMvc mvc, FonteRepository fontes) {
        this.mvc = mvc;
        this.fontes = fontes;
    }

    @BeforeEach
    void gerarToken() {
        Fonte fonte = fontes.findByNome("Fonte genérica de teste")
                .orElseGet(() -> new Fonte("Fonte genérica de teste", TipoFonte.GENERICO, null));
        token = fonte.gerarToken();
        fontes.save(fonte);
    }

    @Test
    void exigeToken() throws Exception {
        mvc.perform(post(ROTA).contentType(MediaType.APPLICATION_JSON).content(EVENTO))
                .andExpect(status().isUnauthorized())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(401));
    }

    @Test
    void aceitaEventoDeduplicaReenvio() throws Exception {
        mvc.perform(post(ROTA)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EVENTO))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.aceitos").value(1))
                .andExpect(jsonPath("$.repetidos").value(0));
        mvc.perform(post(ROTA)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(EVENTO))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.aceitos").value(0))
                .andExpect(jsonPath("$.repetidos").value(1));
    }

    @Test
    void descreveCamposInvalidos() throws Exception {
        mvc.perform(post(ROTA)
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventos\":[{}]}"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.campos['eventos[0].chave']").isString());
    }
}
