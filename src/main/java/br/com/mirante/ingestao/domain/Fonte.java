package br.com.mirante.ingestao.domain;

import br.com.mirante.shared.auditoria.Auditavel;
import br.com.mirante.shared.security.Tokens;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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

/** Ferramenta ou máquina que envia eventos. A API autentica pelo token, guardado só como hash. */
@Entity
@Table(name = "fontes")
public class Fonte implements Auditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Generated
    @Column(name = "public_id", insertable = false, updatable = false)
    private UUID publicId;

    private String nome;

    @Enumerated(EnumType.STRING)
    private TipoFonte tipo;

    private String descricao;

    @Column(name = "token_hash")
    private String tokenHash;

    private boolean ativa = true;

    @Column(name = "ultimo_evento_em", insertable = false, updatable = false)
    private Instant ultimoEventoEm;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Fonte() {}

    public Fonte(String nome, TipoFonte tipo, String descricao) {
        this.nome = nome;
        this.tipo = tipo;
        this.descricao = descricao;
    }

    public void atualizar(String nome, TipoFonte tipo, String descricao, boolean ativa) {
        this.nome = nome;
        this.tipo = tipo;
        this.descricao = descricao;
        this.ativa = ativa;
    }

    /** Gera um token novo (o anterior deixa de valer) e devolve o valor puro, que só é mostrado agora. */
    public String gerarToken() {
        String token = Tokens.gerar();
        this.tokenHash = Tokens.hash(token);
        return token;
    }

    public void revogarToken() {
        this.tokenHash = null;
    }

    public boolean temToken() {
        return tokenHash != null;
    }

    @Override
    public String entidadeAuditoria() {
        return "Fonte";
    }

    @Override
    public Map<String, Object> camposAuditados() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", nome);
        m.put("tipo", tipo == null ? null : tipo.name());
        m.put("descricao", descricao);
        m.put("ativa", ativa);
        m.put("token", tokenHash == null ? "sem token" : "token " + tokenHash.substring(0, 8) + "…");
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

    public TipoFonte getTipo() {
        return tipo;
    }

    public String getDescricao() {
        return descricao;
    }

    public boolean isAtiva() {
        return ativa;
    }

    public Instant getUltimoEventoEm() {
        return ultimoEventoEm;
    }
}
