package br.com.mirante.ingestao.domain;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.Map;

/**
 * Contrato agnóstico de ferramenta (versão 1): todo adaptador traduz o que recebe para este formato, e o
 * endpoint genérico {@code POST /api/ingestao/eventos} aceita exatamente estes campos em JSON.
 *
 * @param chave           identifica o fato dentro da sessão; repetir a mesma chave não duplica o evento
 * @param tipo            o que aconteceu
 * @param ocorridoEm      quando aconteceu (ISO-8601)
 * @param sessao          id da sessão na ferramenta de origem
 * @param agente          id do agente na ferramenta; nulo = agente principal da sessão
 * @param chamadaOrigem   id da chamada de ferramenta que criou este subagente (liga o subagente ao pai)
 * @param nomeAgente      tipo ou papel do agente (ex.: "Explore")
 * @param tarefaAgente    descrição curta da tarefa do subagente
 * @param modelo          modelo de IA usado nesta mensagem/agente
 * @param ferramenta      nome da ferramenta chamada (FERRAMENTA_INICIO/FIM)
 * @param resumo          texto curto para a linha do tempo (é truncado no servidor)
 * @param diretorio       diretório de trabalho (associa a sessão a uma frente)
 * @param branch          branch git
 * @param tituloSessao    título da sessão
 * @param tokensEntrada   tokens de entrada a somar no agente
 * @param tokensSaida     tokens de saída a somar no agente
 * @param dados           detalhes extras (gravados em JSONB)
 */
public record EventoNormalizado(
        @NotBlank @Size(max = 200) String chave,
        @NotNull TipoEvento tipo,
        @NotNull Instant ocorridoEm,
        @NotBlank @Size(max = 120) String sessao,
        @Size(max = 120) String agente,
        @Size(max = 120) String chamadaOrigem,
        @Size(max = 120) String nomeAgente,
        String tarefaAgente,
        @Size(max = 80) String modelo,
        @Size(max = 120) String ferramenta,
        String resumo,
        @Size(max = 500) String diretorio,
        @Size(max = 200) String branch,
        @Size(max = 200) String tituloSessao,
        @PositiveOrZero Long tokensEntrada,
        @PositiveOrZero Long tokensSaida,
        Map<String, Object> dados) {

    /** Tokens ausentes no JSON valem zero; a hora é truncada em microssegundos (precisão do PostgreSQL). */
    public EventoNormalizado {
        tokensEntrada = tokensEntrada == null ? 0L : tokensEntrada;
        tokensSaida = tokensSaida == null ? 0L : tokensSaida;
        ocorridoEm = ocorridoEm == null ? null : ocorridoEm.truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }

    public static Builder de(TipoEvento tipo, String sessao, String chave, Instant ocorridoEm) {
        return new Builder(tipo, sessao, chave, ocorridoEm);
    }

    public boolean doAgentePrincipal() {
        return agente == null || agente.isBlank();
    }

    public EventoNormalizado comResumo(String novoResumo) {
        return new EventoNormalizado(
                chave,
                tipo,
                ocorridoEm,
                sessao,
                agente,
                chamadaOrigem,
                nomeAgente,
                tarefaAgente,
                modelo,
                ferramenta,
                novoResumo,
                diretorio,
                branch,
                tituloSessao,
                tokensEntrada,
                tokensSaida,
                dados);
    }

    /** Montagem legível para os adaptadores. */
    public static final class Builder {
        private final TipoEvento tipo;
        private final String sessao;
        private final String chave;
        private final Instant ocorridoEm;
        private String agente;
        private String chamadaOrigem;
        private String nomeAgente;
        private String tarefaAgente;
        private String modelo;
        private String ferramenta;
        private String resumo;
        private String diretorio;
        private String branch;
        private String tituloSessao;
        private long tokensEntrada;
        private long tokensSaida;
        private Map<String, Object> dados;

        private Builder(TipoEvento tipo, String sessao, String chave, Instant ocorridoEm) {
            this.tipo = tipo;
            this.sessao = sessao;
            this.chave = chave;
            this.ocorridoEm = ocorridoEm;
        }

        public Builder agente(String v) {
            this.agente = v;
            return this;
        }

        public Builder chamadaOrigem(String v) {
            this.chamadaOrigem = v;
            return this;
        }

        public Builder nomeAgente(String v) {
            this.nomeAgente = v;
            return this;
        }

        public Builder tarefaAgente(String v) {
            this.tarefaAgente = v;
            return this;
        }

        public Builder modelo(String v) {
            this.modelo = v;
            return this;
        }

        public Builder ferramenta(String v) {
            this.ferramenta = v;
            return this;
        }

        public Builder resumo(String v) {
            this.resumo = v;
            return this;
        }

        public Builder diretorio(String v) {
            this.diretorio = v;
            return this;
        }

        public Builder branch(String v) {
            this.branch = v;
            return this;
        }

        public Builder tituloSessao(String v) {
            this.tituloSessao = v;
            return this;
        }

        public Builder tokens(long entrada, long saida) {
            this.tokensEntrada = entrada;
            this.tokensSaida = saida;
            return this;
        }

        public Builder dados(Map<String, Object> v) {
            this.dados = v;
            return this;
        }

        public EventoNormalizado build() {
            return new EventoNormalizado(
                    chave,
                    tipo,
                    ocorridoEm,
                    sessao,
                    agente,
                    chamadaOrigem,
                    nomeAgente,
                    tarefaAgente,
                    modelo,
                    ferramenta,
                    resumo,
                    diretorio,
                    branch,
                    tituloSessao,
                    tokensEntrada,
                    tokensSaida,
                    dados);
        }
    }
}
