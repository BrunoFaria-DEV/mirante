package br.com.mirante.acesso.admin;

import br.com.mirante.acesso.domain.Usuario;
import br.com.mirante.acesso.domain.UsuarioRepository;
import java.nio.charset.StandardCharsets;
import org.springframework.stereotype.Component;
import org.springframework.validation.Errors;

@Component
class UsuarioValidator {
    private final UsuarioRepository usuarios;

    UsuarioValidator(UsuarioRepository usuarios) {
        this.usuarios = usuarios;
    }

    void validar(UsuarioForm form, Usuario registro, Errors erros) {
        Long ignorarId = registro == null ? null : registro.getId();
        if (!erros.hasFieldErrors("email") && usuarios.emailEmUso(form.email(), ignorarId)) {
            erros.rejectValue("email", "emUso", "Este e-mail já está em uso.");
        }

        if (form.senha() == null || form.senha().isBlank()) {
            if (registro == null) {
                erros.rejectValue("senha", "obrigatoria", "Informe a senha.");
            }
        } else if (form.senha().length() < 10) {
            erros.rejectValue("senha", "curta", "Use pelo menos 10 caracteres.");
        } else if (form.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            erros.rejectValue("senha", "longa", "Use uma senha de até 72 bytes.");
        }
    }
}
