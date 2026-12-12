package br.com.mirante.monitoramento.web;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public record TipoEventoView(String codigo, String rotulo) {
    static final List<TipoEventoView> OPCOES = List.of(
            de("SESSAO_INICIO", "Início da sessão"),
            de("SESSAO_FIM", "Fim da sessão"),
            de("PROMPT", "Prompt"),
            de("FERRAMENTA_INICIO", "Início da ferramenta"),
            de("FERRAMENTA_FIM", "Fim da ferramenta"),
            de("MENSAGEM", "Mensagem"),
            de("AGUARDANDO", "Aguardando você"),
            de("OCIOSO", "Ocioso"),
            de("SUBAGENTE_INICIO", "Início do subagente"),
            de("SUBAGENTE_FIM", "Fim do subagente"),
            de("ERRO", "Erro"),
            de("LIMITE_USO", "Limite de uso"));

    static final Map<String, String> ROTULOS =
            OPCOES.stream().collect(Collectors.toUnmodifiableMap(TipoEventoView::codigo, TipoEventoView::rotulo));

    static TipoEventoView de(String codigo, String rotulo) {
        return new TipoEventoView(codigo, rotulo);
    }
}
