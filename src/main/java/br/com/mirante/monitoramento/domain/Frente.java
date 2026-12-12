package br.com.mirante.monitoramento.domain;

import br.com.mirante.shared.auditoria.Auditavel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UpdateTimestamp;

/** Frente de trabalho: agrupa sessões. A sessão entra na frente cujo padrão é prefixo do diretório dela. */
@Entity
@Table(name = "frentes")
public class Frente implements Auditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Generated
    @Column(name = "public_id", insertable = false, updatable = false)
    private UUID publicId;

    private String nome;
    private String descricao;
    private String cor = "#2f6f4f";

    @Column(name = "padrao_diretorio")
    private String padraoDiretorio;

    private int ordem;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Frente() {}

    public Frente(String nome) {
        this.nome = nome;
    }

    public void atualizar(String nome, String descricao, String cor, String padraoDiretorio, int ordem) {
        this.nome = nome;
        this.descricao = descricao;
        this.cor = cor;
        this.padraoDiretorio = padraoDiretorio == null || padraoDiretorio.isBlank() ? null : padraoDiretorio.strip();
        this.ordem = ordem;
    }

    public boolean abrange(String diretorio) {
        return padraoDiretorio != null && diretorio != null && diretorio.startsWith(padraoDiretorio);
    }

    @Override
    public String entidadeAuditoria() {
        return "Frente";
    }

    @Override
    public Map<String, Object> camposAuditados() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", nome);
        m.put("descricao", descricao);
        m.put("cor", cor);
        m.put("padraoDiretorio", padraoDiretorio);
        m.put("ordem", ordem);
        return m;
    }

    @Override
    public Long getId() {
        return id;
    }

    public UUID getPublicId() {
        return publicId;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public String getCor() {
        return cor;
    }

    public String getPadraoDiretorio() {
        return padraoDiretorio;
    }

    public int getOrdem() {
        return ordem;
    }
}
