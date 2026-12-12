package br.com.mirante.monitoramento.web;

import br.com.mirante.monitoramento.app.ConsultaMonitoramento;
import br.com.mirante.monitoramento.domain.Agente;
import br.com.mirante.monitoramento.domain.Sessao;
import br.com.mirante.monitoramento.domain.StatusSessao;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

record PainelDados(List<Grupo> frentes, List<Contador> contadores, List<Resumo> aguardando) {
    record Contador(StatusSessao status, String rotulo, long total) {}

    record Grupo(UUID publicId, int ordem, String nome, String cor, List<Resumo> sessoes) {}

    record Resumo(
            UUID publicId,
            String nome,
            String diretorio,
            String branch,
            String fonte,
            StatusSessao status,
            String rotuloStatus,
            Instant ultimaAtividadeEm,
            List<AgenteResumo> agentes) {
        static Resumo de(Sessao s, ConsultaMonitoramento.Painel painel) {
            var agentes = painel.agentes().getOrDefault(s.getId(), List.of());
            return new Resumo(
                    s.getPublicId(),
                    s.getNomeExibicao(),
                    s.getDiretorio(),
                    s.getBranch(),
                    painel.fontes().get(s.getFonteId()),
                    s.getStatus(),
                    s.getStatus().getRotulo(),
                    s.getUltimaAtividadeEm(),
                    agentes.stream().map(AgenteResumo::de).toList());
        }
    }

    record AgenteResumo(UUID publicId, String tipo, String nome, String status, String rotuloStatus, String atividade) {
        static AgenteResumo de(Agente a) {
            return new AgenteResumo(
                    a.getPublicId(),
                    a.getTipo().name(),
                    a.getNome(),
                    a.getStatus().name(),
                    a.getStatus().getRotulo(),
                    a.getAtividadeAtual());
        }
    }

    static PainelDados de(ConsultaMonitoramento.Painel painel) {
        var porFrente = painel.sessoes().stream()
                .filter(s -> s.getFrente() != null)
                .collect(Collectors.groupingBy(s -> s.getFrente().getId()));
        var grupos = new ArrayList<Grupo>();
        for (var frente : painel.frentes()) {
            var resumos = porFrente.getOrDefault(frente.getId(), List.of()).stream()
                    .map(s -> Resumo.de(s, painel))
                    .toList();
            grupos.add(new Grupo(frente.getPublicId(), frente.getOrdem(), frente.getNome(), frente.getCor(), resumos));
        }
        grupos.add(new Grupo(
                null,
                Integer.MAX_VALUE,
                "Sem frente",
                null,
                painel.sessoes().stream()
                        .filter(s -> s.getFrente() == null)
                        .map(s -> Resumo.de(s, painel))
                        .toList()));

        var totais = painel.sessoes().stream().collect(Collectors.groupingBy(Sessao::getStatus, Collectors.counting()));
        var contadores = List.of(StatusSessao.values()).stream()
                .map(status -> new Contador(status, status.getRotulo(), totais.getOrDefault(status, 0L)))
                .toList();
        var aguardando = painel.sessoes().stream()
                .filter(s -> s.getStatus() == StatusSessao.AGUARDANDO)
                .map(s -> Resumo.de(s, painel))
                .toList();
        return new PainelDados(grupos, contadores, aguardando);
    }
}
