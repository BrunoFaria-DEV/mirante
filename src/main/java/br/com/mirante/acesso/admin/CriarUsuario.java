package br.com.mirante.acesso.admin;

import br.com.mirante.acesso.app.GerenciarUsuarios;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Aplica a opção de criar um usuário desativado na mesma transação da criação. */
@Service
class CriarUsuario {
    private final GerenciarUsuarios usuarios;

    CriarUsuario(GerenciarUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    @Transactional
    public void executar(UsuarioForm form, Long editorId) {
        var usuario = usuarios.criar(form.nome(), form.email(), form.senha(), form.perfil());
        if (!form.ativo()) {
            usuarios.editar(usuario.getPublicId(), form.nome(), form.email(), false, form.perfil(), null, editorId);
        }
    }
}
