package br.com.mirante.monitoramento.domain;

import static br.com.mirante.ingestao.domain.TipoEvento.FERRAMENTA_FIM;
import static br.com.mirante.ingestao.domain.TipoEvento.FERRAMENTA_INICIO;
import static br.com.mirante.ingestao.domain.TipoEvento.PROMPT;
import static br.com.mirante.ingestao.domain.TipoEvento.SESSAO_FIM;
import static br.com.mirante.ingestao.domain.TipoEvento.SESSAO_INICIO;
import static br.com.mirante.ingestao.domain.TipoEvento.SUBAGENTE_FIM;
import static br.com.mirante.monitoramento.domain.StatusAgente.*;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class MaquinaDeStatusTest {

    @Test
    void transicoesDoAgentePrincipal() {
        assertThat(MaquinaDeStatus.proximo(PENSANDO, SESSAO_INICIO, TipoAgente.PRINCIPAL))
                .isEqualTo(OCIOSO);
        assertThat(MaquinaDeStatus.proximo(OCIOSO, PROMPT, TipoAgente.PRINCIPAL))
                .isEqualTo(PENSANDO);
        assertThat(MaquinaDeStatus.proximo(PENSANDO, FERRAMENTA_INICIO, TipoAgente.PRINCIPAL))
                .isEqualTo(EXECUTANDO);
        assertThat(MaquinaDeStatus.proximo(EXECUTANDO, FERRAMENTA_FIM, TipoAgente.PRINCIPAL))
                .isEqualTo(PENSANDO);
        assertThat(MaquinaDeStatus.proximo(PENSANDO, SESSAO_FIM, TipoAgente.PRINCIPAL))
                .isEqualTo(CONCLUIDO);
    }

    @Test
    void semCotaSoSaiQuandoVoltaATrabalhar() {
        var limite = br.com.mirante.ingestao.domain.TipoEvento.LIMITE_USO;
        var ocioso = br.com.mirante.ingestao.domain.TipoEvento.OCIOSO;
        assertThat(MaquinaDeStatus.proximo(EXECUTANDO, limite, TipoAgente.PRINCIPAL))
                .isEqualTo(SEM_COTA);
        assertThat(MaquinaDeStatus.proximo(SEM_COTA, FERRAMENTA_FIM, TipoAgente.PRINCIPAL))
                .isEqualTo(SEM_COTA);
        assertThat(MaquinaDeStatus.proximo(SEM_COTA, ocioso, TipoAgente.PRINCIPAL))
                .isEqualTo(SEM_COTA);
        assertThat(MaquinaDeStatus.proximo(SEM_COTA, PROMPT, TipoAgente.PRINCIPAL))
                .isEqualTo(PENSANDO);
        assertThat(MaquinaDeStatus.daSessao(false, List.of(SEM_COTA, CONCLUIDO)))
                .isEqualTo(StatusSessao.AGUARDANDO_COTA);
    }

    @Test
    void conclusaoDoSubagenteResisteAEventoAtrasado() {
        assertThat(MaquinaDeStatus.proximo(EXECUTANDO, SUBAGENTE_FIM, TipoAgente.SUBAGENTE))
                .isEqualTo(CONCLUIDO);
        assertThat(MaquinaDeStatus.proximo(CONCLUIDO, PROMPT, TipoAgente.SUBAGENTE))
                .isEqualTo(CONCLUIDO);
    }

    @Test
    void sessaoPriorizaEncerramentoEAguardando() {
        assertThat(MaquinaDeStatus.daSessao(false, List.of(OCIOSO, CONCLUIDO))).isEqualTo(StatusSessao.OCIOSA);
        assertThat(MaquinaDeStatus.daSessao(false, List.of(PENSANDO, OCIOSO))).isEqualTo(StatusSessao.ATIVA);
        assertThat(MaquinaDeStatus.daSessao(false, List.of(PENSANDO, AGUARDANDO)))
                .isEqualTo(StatusSessao.AGUARDANDO);
        assertThat(MaquinaDeStatus.daSessao(true, List.of(AGUARDANDO))).isEqualTo(StatusSessao.ENCERRADA);
    }
}
