package br.com.mirante.acesso.domain;

import br.com.mirante.shared.auditoria.Auditavel;
import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "perfis")
public class Perfil implements Auditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Generated
    @Column(name = "public_id", insertable = false, updatable = false)
    private UUID publicId;

    private String nome;
    private String descricao;
    private boolean sistema;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "perfis_permissoes", joinColumns = @JoinColumn(name = "perfil_id"))
    @Column(name = "permissao")
    @Enumerated(EnumType.STRING)
    private Set<Permissao> permissoes = EnumSet.noneOf(Permissao.class);

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Perfil() {}

    public Perfil(String nome) {
        this.nome = nome;
    }

    public void atualizar(String nome, String descricao, Set<Permissao> permissoes) {
        this.nome = nome;
        this.descricao = descricao;
        this.permissoes.clear();
        this.permissoes.addAll(permissoes);
    }

    @Override
    public String entidadeAuditoria() {
        return "Perfil";
    }

    @Override
    public Map<String, Object> camposAuditados() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", nome);
        m.put("descricao", descricao);
        m.put("permissoes", new TreeSet<>(permissoes.stream().map(Enum::name).toList()));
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

    public boolean isSistema() {
        return sistema;
    }

    public Set<Permissao> getPermissoes() {
        return permissoes;
    }
}
