package br.com.mirante.monitoramento.app;

import br.com.mirante.ingestao.domain.DestinoEventos;
import br.com.mirante.ingestao.domain.EventoNormalizado;
import br.com.mirante.ingestao.domain.TipoEvento;
import br.com.mirante.monitoramento.domain.Agente;
import br.com.mirante.monitoramento.domain.AgenteRepository;
import br.com.mirante.monitoramento.domain.AtividadeRegistrada;
import br.com.mirante.monitoramento.domain.EventoRepository;
import br.com.mirante.monitoramento.domain.FrenteRepository;
import br.com.mirante.monitoramento.domain.LimiteDeUsoAtingido;
import br.com.mirante.monitoramento.domain.MaquinaDeStatus;
import br.com.mirante.monitoramento.domain.Sessao;
import br.com.mirante.monitoramento.domain.SessaoRepository;
import br.com.mirante.monitoramento.domain.TipoAgente;
import java.sql.Timestamp;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Aplica um evento normalizado: garante sessão e agente, grava o evento (deduplicado), atualiza status e
 * atividade, e avisa as telas. A sessão fica travada durante a transação, então eventos da mesma sessão vindos
 * de hooks e transcrições ao mesmo tempo não se atropelam.
 */
@Service
class RegistrarEvento implements DestinoEventos {

    private final JdbcClient jdbc;
    private final SessaoRepository sessoes;
    private final AgenteRepository agentes;
    private final EventoRepository eventos;
    private final FrenteRepository frentes;
    private final ApplicationEventPublisher publicador;

    RegistrarEvento(
            JdbcClient jdbc,
            SessaoRepository sessoes,
            AgenteRepository agentes,
            EventoRepository eventos,
            FrenteRepository frentes,
            ApplicationEventPublisher publicador) {
        this.jdbc = jdbc;
        this.sessoes = sessoes;
        this.agentes = agentes;
        this.eventos = eventos;
        this.frentes = frentes;
        this.publicador = publicador;
    }

    @Override
    @Transactional
    public boolean registrar(long fonteId, EventoNormalizado e) {
        Sessao sessao = garantirSessao(fonteId, e);
        sessao.aplicarMetadados(e.tituloSessao(), e.diretorio(), e.branch(), e.doAgentePrincipal() ? e.modelo() : null);
        if (sessao.getFrente() == null && sessao.getDiretorio() != null) {
            frentes.comPadrao().stream()
                    .filter(f -> f.abrange(sessao.getDiretorio()))
                    .findFirst()
                    .ifPresent(sessao::associar);
        }

        Agente agente = garantirAgente(sessao, e);
        agente.aplicarMetadados(e.nomeAgente(), e.tarefaAgente(), e.modelo(), e.tokensEntrada(), e.tokensSaida());

        boolean novo = e.tipo() != TipoEvento.METADADOS
                && eventos.inserir(
                        sessao.getId(),
                        agente.getId(),
                        agente.getTipo() == TipoAgente.SUBAGENTE,
                        e.tipo(),
                        e.ferramenta(),
                        e.resumo(),
                        e.dados(),
                        e.ocorridoEm(),
                        e.chave());
        if (novo) {
            agente.aplicar(e.tipo(), e.ocorridoEm(), e.ferramenta(), e.resumo());
            sessao.registrarAtividade(e.ocorridoEm(), e.tipo());
            if (e.tipo() == TipoEvento.LIMITE_USO) {
                publicador.publishEvent(new LimiteDeUsoAtingido(
                        sessao.getId(), sessao.getPublicId(), retomarEm(e), e.resumo(), e.ocorridoEm()));
            }
        }
        List<Agente> todos = agentes.daSessao(sessao.getId());
        sessao.definirStatus(MaquinaDeStatus.daSessao(
                sessao.encerrada(), todos.stream().map(Agente::getStatus).toList()));
        publicador.publishEvent(new AtividadeRegistrada(sessao.getPublicId()));
        return novo;
    }

    private static java.time.Instant retomarEm(EventoNormalizado e) {
        Object valor = e.dados() == null ? null : e.dados().get("retomarEm");
        if (valor == null) {
            return null;
        }
        try {
            return java.time.Instant.parse(valor.toString());
        } catch (java.time.format.DateTimeParseException ex) {
            return null;
        }
    }

    private Sessao garantirSessao(long fonteId, EventoNormalizado e) {
        Timestamp quando = Timestamp.from(e.ocorridoEm());
        jdbc.sql("""
                INSERT INTO sessoes (fonte_id, id_externo, iniciada_em, ultima_atividade_em)
                VALUES (?, ?, ?, ?) ON CONFLICT (fonte_id, id_externo) DO NOTHING""").params(fonteId, e.sessao(), quando, quando).update();
        return sessoes.travar(fonteId, e.sessao()).orElseThrow();
    }

    private Agente garantirAgente(Sessao sessao, EventoNormalizado e) {
        boolean principal = e.doAgentePrincipal();
        String idExterno = principal ? Agente.PRINCIPAL : e.agente();
        Timestamp quando = Timestamp.from(e.ocorridoEm());
        jdbc.sql("""
                INSERT INTO agentes (sessao_id, id_externo, tipo, iniciado_em, ultima_atividade_em)
                VALUES (?, ?, ?, ?, ?) ON CONFLICT (sessao_id, id_externo) DO NOTHING""")
                .params(sessao.getId(), idExterno, principal ? "PRINCIPAL" : "SUBAGENTE", quando, quando)
                .update();
        Agente agente =
                agentes.findBySessaoIdAndIdExterno(sessao.getId(), idExterno).orElseThrow();
        if (!principal) {
            definirPai(sessao, agente, e.chamadaOrigem());
        }
        return agente;
    }

    /** Pai = quem fez a chamada que criou o subagente; sem essa informação, o agente principal. */
    private void definirPai(Sessao sessao, Agente agente, String chamadaOrigem) {
        Long paiId = chamadaOrigem == null
                ? null
                : eventos.agenteDaChamada(sessao.getId(), chamadaOrigem).orElse(null);
        if (paiId != null && !paiId.equals(agente.getId())) {
            if (agente.getAgentePai() == null
                    || !paiId.equals(agente.getAgentePai().getId())) {
                agente.definirPai(agentes.getReferenceById(paiId));
            }
            return;
        }
        if (agente.getAgentePai() == null) {
            Timestamp agora = Timestamp.from(java.time.Instant.now());
            jdbc.sql("""
                    INSERT INTO agentes (sessao_id, id_externo, tipo, status, iniciado_em, ultima_atividade_em)
                    VALUES (?, ?, 'PRINCIPAL', 'OCIOSO', ?, ?) ON CONFLICT (sessao_id, id_externo) DO NOTHING""")
                    .params(sessao.getId(), Agente.PRINCIPAL, Timestamp.from(sessao.getIniciadaEm()), agora)
                    .update();
            agentes.findBySessaoIdAndIdExterno(sessao.getId(), Agente.PRINCIPAL).ifPresent(agente::definirPai);
        }
    }
}
