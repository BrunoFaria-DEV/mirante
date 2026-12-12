package br.com.mirante.ingestao.domain;

public enum TipoFonte {
    CLAUDE_CODE("Claude Code"),
    OTEL("OpenTelemetry"),
    GENERICO("Genérico (JSON)");

    private final String rotulo;

    TipoFonte(String rotulo) {
        this.rotulo = rotulo;
    }

    public String getRotulo() {
        return rotulo;
    }
}
