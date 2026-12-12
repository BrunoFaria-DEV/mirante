package br.com.mirante.monitoramento.domain;

public enum StatusSessao {
    ATIVA("Ativa"),
    AGUARDANDO("Aguardando você"),
    AGUARDANDO_COTA("Aguardando cota"),
    OCIOSA("Ociosa"),
    INATIVA("Inativa"),
    ENCERRADA("Encerrada");

    private final String rotulo;

    StatusSessao(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
