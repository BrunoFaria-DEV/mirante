package br.com.mirante.acesso.app;

import br.com.mirante.acesso.domain.Perfil;
import br.com.mirante.acesso.domain.PerfilRepository;
import br.com.mirante.acesso.domain.Usuario;
import br.com.mirante.acesso.domain.UsuarioRepository;
import br.com.mirante.shared.auditoria.Auditor;
import br.com.mirante.shared.erro.RegraNegocioException;
import java.util.UUID;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Criação, edição e exclusão de usuários, com auditoria. */
@Service
public class GerenciarUsuarios {

    private final UsuarioRepository usuarios;
    private final PerfilRepository perfis;
    private final PasswordEncoder senhas;
    private final Auditor auditor;

    GerenciarUsuarios(UsuarioRepository usuarios, PerfilRepository perfis, PasswordEncoder senhas, Auditor auditor) {
        this.usuarios = usuarios;
        this.perfis = perfis;
        this.senhas = senhas;
        this.auditor = auditor;
    }

    @Transactional
    public Usuario criar(String nome, String email, String senha, UUID perfilId) {
        Usuario u = usuarios.save(new Usuario(nome, email.trim(), senhas.encode(senha), perfis.obter(perfilId)));
        auditor.criacao(u);
        return u;
    }

    /** Primeiro acesso: cria o administrador inicial (só funciona com a tabela vazia). */
    @Transactional
    public Usuario criarAdministradorInicial(String nome, String email, String senha) {
        if (usuarios.count() > 0) {
            throw new RegraNegocioException("A instalação já tem usuários.");
        }
        Perfil admin = perfis.findByNome("Administrador")
                .orElseThrow(() -> new IllegalStateException("Perfil Administrador ausente (migration V1)."));
        Usuario u = usuarios.save(new Usuario(nome, email.trim(), senhas.encode(senha), admin));
        auditor.criacao(u);
        return u;
    }

    @Transactional
    public void editar(
            UUID id, String nome, String email, boolean ativo, UUID perfilId, String novaSenha, Long editorId) {
        Usuario u = usuarios.obter(id);
        if (u.getId().equals(editorId) && !ativo) {
            throw new RegraNegocioException("Você não pode desativar o próprio usuário.");
        }
        var antes = u.camposAuditados();
        u.atualizar(nome, email.trim(), ativo, perfis.obter(perfilId));
        if (novaSenha != null && !novaSenha.isBlank()) {
            u.trocarSenha(senhas.encode(novaSenha));
        }
        auditor.alteracao(antes, u);
    }

    @Transactional
    public void excluir(UUID id, Long editorId) {
        Usuario u = usuarios.obter(id);
        if (u.getId().equals(editorId)) {
            throw new RegraNegocioException("Você não pode excluir o próprio usuário.");
        }
        auditor.exclusao(u);
        usuarios.delete(u);
        usuarios.flush();
    }
}
