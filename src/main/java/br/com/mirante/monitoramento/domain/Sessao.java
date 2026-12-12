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

/** Uma sessão de trabalho numa ferramenta de IA (ex.: uma conversa do Claude Code). */
@Entity
@Table(name = "sessoes")
public class Sessao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Generated
    @Column(name = "public_id", insertable = false, updatable = false)
    private UUID publicId;

    @Column(name = "fonte_id")
    private Long fonteId;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "frente_id")
    private Frente frente;

    @Column(name = "id_externo")
    private String idExterno;

    private String titulo;
    private String diretorio;
    private String branch;
    private String modelo;

    @Enumerated(EnumType.STRING)
    private StatusSessao status = StatusSessao.ATIVA;

    private boolean arquivada;

    @Column(name = "sessao_pai_id")
    private Long sessaoPaiId;

    @Column(name = "agente_pai_id")
    private Long agentePaiId;

    @Column(name = "retomada_ativa")
    private boolean retomadaAtiva = true;

    @Column(name = "iniciada_em")
    private Instant iniciadaEm;

    @Column(name = "ultima_atividade_em")
    private Instant ultimaAtividadeEm;

    @Column(name = "encerrada_em")
    private Instant encerradaEm;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Sessao() {}

    /** Preenche metadados; título manual (custom title) sempre vence, os demais só quando vazios ou mais novos. */
    public void aplicarMetadados(String titulo, String diretorio, String branch, String modelo) {
        if (titulo != null && !titulo.isBlank()) {
            this.titulo = titulo;
        }
        if (diretorio != null && !diretorio.isBlank() && this.diretorio == null) {
            this.diretorio = diretorio;
        }
        if (branch != null && !branch.isBlank()) {
            this.branch = branch;
        }
        if (modelo != null && !modelo.isBlank()) {
            this.modelo = modelo;
        }
    }

    public void associar(Frente frente) {
        this.frente = frente;
    }

    /** Registra a atividade; eventos antigos (importados depois) não mexem no "último" nem reabrem a sessão. */
    public void registrarAtividade(Instant quando, TipoEvento tipo) {
        if (quando.isBefore(iniciadaEm)) {
            iniciadaEm = quando;
        }
        if (quando.isBefore(ultimaAtividadeEm)) {
            return;
        }
        ultimaAtividadeEm = quando;
        if (tipo == TipoEvento.SESSAO_FIM) {
            encerradaEm = quando;
        } else if (encerradaEm != null && tipo != TipoEvento.METADADOS) {
            encerradaEm = null;
        }
    }

    public void definirStatus(StatusSessao status) {
        this.status = status;
    }

    public void arquivar(boolean arquivada) {
        this.arquivada = arquivada;
    }

    public void definirRetomada(boolean ativa) {
        this.retomadaAtiva = ativa;
    }

    public Long getSessaoPaiId() {
        return sessaoPaiId;
    }

    public Long getAgentePaiId() {
        return agentePaiId;
    }

    public boolean isRetomadaAtiva() {
        return retomadaAtiva;
    }

    public boolean encerrada() {
        return encerradaEm != null;
    }

    public Long getId() {
        return id;
    }

    public UUID getPublicId() {
        return publicId;
    }

    public Long getFonteId() {
        return fonteId;
    }

    public Frente getFrente() {
        return frente;
    }

    public String getIdExterno() {
        return idExterno;
    }

    public String getTitulo() {
        return titulo;
    }

    public String getDiretorio() {
        return diretorio;
    }

    public String getBranch() {
        return branch;
    }

    public String getModelo() {
        return modelo;
    }

    public StatusSessao getStatus() {
        return status;
    }

    public boolean isArquivada() {
        return arquivada;
    }

    public Instant getIniciadaEm() {
        return iniciadaEm;
    }

    public Instant getUltimaAtividadeEm() {
        return ultimaAtividadeEm;
    }

    public Instant getEncerradaEm() {
        return encerradaEm;
    }

    /** Título para exibir: o da ferramenta, ou o fim do diretório, ou o id. */
    public String getNomeExibicao() {
        if (titulo != null && !titulo.isBlank()) {
            return titulo;
        }
        if (diretorio != null && !diretorio.isBlank()) {
            String d = diretorio.endsWith("/") ? diretorio.substring(0, diretorio.length() - 1) : diretorio;
            return d.substring(d.lastIndexOf('/') + 1);
        }
        return idExterno.length() > 8 ? idExterno.substring(0, 8) : idExterno;
    }
}
