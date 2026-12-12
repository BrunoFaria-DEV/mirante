package br.com.mirante.monitoramento.domain;

public enum StatusAgente {
    PENSANDO("Pensando"),
    EXECUTANDO("Executando"),
    AGUARDANDO("Aguardando você"),
    OCIOSO("Ocioso"),
    SEM_COTA("Sem cota"),
    CONCLUIDO("Concluído"),
    ERRO("Erro");

    private final String rotulo;

    StatusAgente(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }

    public boolean trabalhando() {
        return this == PENSANDO || this == EXECUTANDO;
    }
}
