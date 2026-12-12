package br.com.mirante.acesso.domain;

import br.com.mirante.shared.auditoria.Auditavel;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.Generated;
import org.hibernate.annotations.UpdateTimestamp;

@Entity
@Table(name = "usuarios")
public class Usuario implements Auditavel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Generated
    @Column(name = "public_id", insertable = false, updatable = false)
    private UUID publicId;

    private String nome;
    private String email;

    @Column(name = "senha_hash")
    private String senhaHash;

    private boolean ativo = true;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "perfil_id")
    private Perfil perfil;

    @Column(name = "ultimo_acesso_em")
    private Instant ultimoAcessoEm;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private Instant updatedAt;

    protected Usuario() {}

    public Usuario(String nome, String email, String senhaHash, Perfil perfil) {
        this.nome = nome;
        this.email = email;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
    }

    public void atualizar(String nome, String email, boolean ativo, Perfil perfil) {
        this.nome = nome;
        this.email = email;
        this.ativo = ativo;
        this.perfil = perfil;
    }

    public void trocarSenha(String senhaHash) {
        this.senhaHash = senhaHash;
    }

    public void registrarAcesso() {
        this.ultimoAcessoEm = Instant.now();
    }

    @Override
    public String entidadeAuditoria() {
        return "Usuario";
    }

    @Override
    public Map<String, Object> camposAuditados() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("nome", nome);
        m.put("email", email);
        m.put("ativo", ativo);
        m.put("perfil", perfil.getNome());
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

    public String getEmail() {
        return email;
    }

    public String getSenhaHash() {
        return senhaHash;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public Perfil getPerfil() {
        return perfil;
    }

    public Instant getUltimoAcessoEm() {
        return ultimoAcessoEm;
    }
}
