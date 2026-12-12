package br.com.mirante.monitoramento.web;

import br.com.mirante.monitoramento.app.ConsultaMonitoramento;
import br.com.mirante.monitoramento.domain.Agente;
import br.com.mirante.monitoramento.domain.StatusSessao;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

record SessaoDados(SessaoView sessao, List<AgenteView> agentes, List<EventoView> eventos, Long antes, String fuso) {
    record SessaoView(
            UUID publicId,
            String nome,
            String diretorio,
            String branch,
            String modelo,
            String fonte,
            String frente,
            Instant iniciadaEm,
            Instant ultimaAtividadeEm,
            Instant encerradaEm,
            StatusSessao status,
            String rotuloStatus,
            boolean arquivada) {
        static SessaoView de(ConsultaMonitoramento.Detalhe detalhe) {
            var s = detalhe.sessao();
            return new SessaoView(
                    s.getPublicId(),
                    s.getNomeExibicao(),
                    s.getDiretorio(),
                    s.getBranch(),
                    s.getModelo(),
                    detalhe.fonte(),
                    s.getFrente() == null ? null : s.getFrente().getNome(),
                    s.getIniciadaEm(),
                    s.getUltimaAtividadeEm(),
                    s.getEncerradaEm(),
                    s.getStatus(),
                    s.getStatus().getRotulo(),
                    s.isArquivada());
        }
    }

    record AgenteView(
            UUID id,
            UUID pai,
            String tipo,
            String nome,
            String tarefa,
            String modelo,
            String status,
            String rotuloStatus,
            String atividade,
            long tokensEntrada,
            long tokensSaida,
            Instant iniciadoEm,
            Instant encerradoEm) {
        static AgenteView de(Agente a) {
            return new AgenteView(
                    a.getPublicId(),
                    a.getAgentePai() == null ? null : a.getAgentePai().getPublicId(),
                    a.getTipo().name(),
                    a.getNome(),
                    a.getTarefa(),
                    a.getModelo(),
                    a.getStatus().name(),
                    a.getStatus().getRotulo(),
                    a.getAtividadeAtual(),
                    a.getTokensEntrada(),
                    a.getTokensSaida(),
                    a.getIniciadoEm(),
                    a.getEncerradoEm());
        }
    }

    record EventoView(
            long id, UUID agente, String tipo, String rotulo, String ferramenta, String resumo, Instant ocorridoEm) {
        static EventoView de(ConsultaMonitoramento.Linha e) {
            return new EventoView(
                    e.id(),
                    e.agente(),
                    e.tipo(),
                    TipoEventoView.ROTULOS.getOrDefault(e.tipo(), e.tipo()),
                    e.ferramenta(),
                    e.resumo(),
                    e.ocorridoEm());
        }
    }

    static SessaoDados de(ConsultaMonitoramento.LinhaDoTempo dados) {
        return new SessaoDados(
                SessaoView.de(dados.detalhe()),
                dados.agentes().stream().map(AgenteView::de).toList(),
                dados.eventos().stream().map(EventoView::de).toList(),
                dados.antes(),
                dados.fuso());
    }
}
