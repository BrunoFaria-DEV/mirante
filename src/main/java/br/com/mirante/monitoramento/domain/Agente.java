package br.com.mirante.monitoramento.domain;

import br.com.mirante.ingestao.domain.TipoEvento;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UpdateTimestamp;

/** Agente de uma sessão: o principal ou um subagente (com {@code agentePai}). */
@Entity
@Table(name = "agentes")
public class Agente {

    public static final String PRINCIPAL = "principal";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Generated
    @Column(name = "public_id", insertable = false, updatable = false)
    private UUID publicId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "sessao_id")
    private Sessao sessao;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "agente_pai_id")
    private Agente agentePai;

    @Column(name = "id_externo")
    private String idExterno;

    @Enumerated(EnumType.STRING)
    private TipoAgente tipo;

    private String nome;
    private String tarefa;
    private String modelo;

    @Enumerated(EnumType.STRING)
    private StatusAgente status = StatusAgente.PENSANDO;

    @Column(name = "atividade_atual")
    private String atividadeAtual;

    @Column(name = "tokens_entrada")
    private long tokensEntrada;

    @Column(name = "tokens_saida")
    private long tokensSaida;

    @Column(name = "iniciado_em")
    private Instant iniciadoEm;

    @Column(name = "ultima_atividade_em")
    private Instant ultimaAtividadeEm;

    @Column(name = "encerrado_em")
    private Instant encerradoEm;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Agente() {}

    public void aplicarMetadados(String nome, String tarefa, String modelo, long tokensEntrada, long tokensSaida) {
        if (nome != null && !nome.isBlank()) {
            this.nome = nome;
        }
        if (tarefa != null && !tarefa.isBlank() && this.tarefa == null) {
            this.tarefa = tarefa.length() > 500 ? tarefa.substring(0, 499) + "…" : tarefa;
        }
        if (modelo != null && !modelo.isBlank()) {
            this.modelo = modelo;
        }
        this.tokensEntrada += tokensEntrada;
        this.tokensSaida += tokensSaida;
    }

    public void definirPai(Agente pai) {
        this.agentePai = pai;
    }

    /** Aplica a máquina de status; eventos mais antigos que o último aplicado só entram no histórico. */
    public void aplicar(TipoEvento evento, Instant quando, String ferramenta, String resumo) {
        if (quando.isBefore(iniciadoEm)) {
            iniciadoEm = quando;
        }
        if (evento == TipoEvento.METADADOS || quando.isBefore(ultimaAtividadeEm)) {
            return;
        }
        ultimaAtividadeEm = quando;
        StatusAgente anterior = status;
        status = MaquinaDeStatus.proximo(status, evento, tipo);
        if (anterior == StatusAgente.SEM_COTA && status == StatusAgente.SEM_COTA && evento != TipoEvento.LIMITE_USO) {
            return; // mantém "Sem cota: ..." como atividade
        }
        String texto = MaquinaDeStatus.atividade(evento, ferramenta, resumo);
        atividadeAtual = texto == null ? null : (texto.length() > 500 ? texto.substring(0, 499) + "…" : texto);
        if (status == StatusAgente.CONCLUIDO) {
            encerradoEm = quando;
        } else if (tipo == TipoAgente.PRINCIPAL) {
            encerradoEm = null;
        }
    }

    public Long getId() {
        return id;
    }

    public UUID getPublicId() {
        return publicId;
    }

    public Sessao getSessao() {
        return sessao;
    }

    public Agente getAgentePai() {
        return agentePai;
    }

    public String getIdExterno() {
        return idExterno;
    }

    public TipoAgente getTipo() {
        return tipo;
    }

    public String getNome() {
        return nome;
    }

    public String getTarefa() {
        return tarefa;
    }

    public String getModelo() {
        return modelo;
    }

    public StatusAgente getStatus() {
        return status;
    }

    public String getAtividadeAtual() {
        return atividadeAtual;
    }

    public long getTokensEntrada() {
        return tokensEntrada;
    }

    public long getTokensSaida() {
        return tokensSaida;
    }

    public Instant getIniciadoEm() {
        return iniciadoEm;
    }

    public Instant getUltimaAtividadeEm() {
        return ultimaAtividadeEm;
    }

    public Instant getEncerradoEm() {
        return encerradoEm;
    }
}
