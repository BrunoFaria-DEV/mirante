package br.com.mirante.adaptadores.claudecode;

import static br.com.mirante.ingestao.domain.TipoEvento.*;
import static org.assertj.core.api.Assertions.assertThat;

import br.com.mirante.adaptadores.claudecode.MapeadorTranscricao.Contexto;
import br.com.mirante.adaptadores.claudecode.MapeadorTranscricao.Subagente;
import br.com.mirante.ingestao.domain.EventoNormalizado;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class MapeadorTranscricaoTest {

    private final JsonMapper json = new JsonMapper();
    private final Set<String> ids = new HashSet<>();
    private final Contexto principal = new Contexto("sessao-1", null, Instant.EPOCH);

    @Test
    void normalizaComandoEIgnoraTagsInternas() {
        var comando = mapear("""
                {"type":"user","message":{"content":"<command-name>/revisar</command-name>"}}
                """, principal, false).eventos();
        assertThat(comando).singleElement().satisfies(evento -> {
            assertThat(evento.tipo()).isEqualTo(PROMPT);
            assertThat(evento.resumo()).isEqualTo("/revisar");
            assertThat(evento.chave()).isEqualTo(ChavesClaudeCode.prompt("/revisar"));
        });
        assertThat(mapear("""
                {"type":"user","message":{"content":"<interno>ignorar</interno>"}}
                """, principal, false).eventos()).isEmpty();
    }

    @Test
    void mapeiaBlocosDaRespostaEContaUsoUmaVezPorMensagem() {
        String linha = """
                {"type":"assistant","uuid":"u1","message":{"id":"m1","model":"modelo-exemplo",
                  "stop_reason":"end_turn","usage":{"input_tokens":5,"cache_creation_input_tokens":3,"output_tokens":2},
                  "content":[{"type":"thinking"},{"type":"text","text":"Pronto"},
                  {"type":"tool_use","name":"Agent","id":"tool-1","input":{"description":"Revisar"}}]}}
                """;
        var eventos = mapear(linha, principal, false).eventos();
        assertThat(eventos)
                .extracting(EventoNormalizado::tipo)
                .containsExactly(MENSAGEM, FERRAMENTA_INICIO, METADADOS, OCIOSO);
        assertThat(eventos.get(0).chave()).isEqualTo("msg:u1:1");
        assertThat(eventos.get(1).dados()).containsEntry("subagente", true);
        assertThat(eventos.get(2).tokensEntrada()).isEqualTo(8);
        assertThat(eventos.get(2).tokensSaida()).isEqualTo(2);
        assertThat(mapear(linha, principal, false).eventos())
                .extracting(EventoNormalizado::tipo)
                .doesNotContain(METADADOS);
    }

    @Test
    void preservaContextoDoSubagenteNoResultadoDaFerramenta() {
        var contexto =
                new Contexto("sessao-1", new Subagente("filho", "revisor", "Revisar", "origem", null), Instant.EPOCH);
        assertThat(mapear("""
                {"type":"user","agentId":"filho","cwd":"/home/ana/projetos/loja","gitBranch":"revisao",
                 "message":{"content":[{"type":"tool_result","tool_use_id":"tool-1","is_error":true}]}}
                """, contexto, false).eventos()).singleElement().satisfies(evento -> {
            assertThat(evento.chave()).isEqualTo("ferramenta:tool-1:fim");
            assertThat(evento.dados()).containsEntry("erro", true);
            assertThat(evento.agente()).isEqualTo("filho");
            assertThat(evento.chamadaOrigem()).isEqualTo("origem");
            assertThat(evento.branch()).isEqualTo("revisao");
        });
    }

    @Test
    void tituloPersonalizadoTemPrioridadeSobreNomeDoAgente() {
        var titulo = mapear("""
                {"type":"custom-title","customTitle":"Loja"}
                """, principal, false);
        assertThat(titulo.temTituloPersonalizado()).isTrue();
        assertThat(titulo.eventos()).extracting(EventoNormalizado::tituloSessao).containsExactly("Loja");
        assertThat(mapear("""
                {"type":"agent-name","agentName":"Revisor"}
                """, principal, titulo.temTituloPersonalizado()).eventos())
                .isEmpty();
    }

    private MapeadorTranscricao.Linha mapear(String linha, Contexto contexto, boolean temTitulo) {
        return MapeadorTranscricao.mapear(json.readTree(linha), contexto, ids, temTitulo);
    }
}
