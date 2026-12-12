package br.com.mirante.adaptadores.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import tools.jackson.databind.json.JsonMapper;

class DescricaoFerramentaTest {

    private final JsonMapper json = new JsonMapper();

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            Bash | {"command":"pwd"} | pwd
            Read | {"file_path":"src/teste.java"} | src/teste.java
            NotebookEdit | {"notebook_path":"exemplo.ipynb"} | exemplo.ipynb
            Grep | {"pattern":"classe","path":"src"} | classe em src
            Glob | {"pattern":"*.java"} | *.java
            WebFetch | {"url":"https://example.invalid"} | https://example.invalid
            WebSearch | {"query":"livros"} | livros
            Agent | {"description":"Revisar testes"} | Revisar testes
            Skill | {"skill":"revisao"} | revisao
            TodoWrite | {} | atualizou a lista de tarefas
            mcp__exemplo__listar | {"numero":4,"filtro":"abertos"} | abertos
            Outra | {"numero":4,"filtro":"abertos"} | abertos
            """)
    void descreveFerramentas(String nome, String entrada, String esperado) {
        assertThat(DescricaoFerramenta.de(nome, json.readTree(entrada))).isEqualTo(esperado);
    }
}
