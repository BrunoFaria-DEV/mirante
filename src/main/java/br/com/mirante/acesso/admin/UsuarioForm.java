package br.com.mirante.acesso.admin;

import br.com.mirante.acesso.domain.Usuario;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

record UsuarioForm(
        @NotBlank(message = "Informe o nome.") @Size(max = 120, message = "Use até 120 caracteres.")
        String nome,

        @NotBlank(message = "Informe o e-mail.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 160, message = "Use até 160 caracteres.")
        String email,

        @Size(max = 100, message = "Use até 100 caracteres.")
        String senha,

        @NotNull(message = "Selecione o perfil.") UUID perfil,
        boolean ativo) {
    UsuarioForm {
        nome = nome == null ? null : nome.strip();
        email = email == null ? null : email.strip();
    }

    static UsuarioForm novo() {
        return new UsuarioForm("", "", "", null, true);
    }

    static UsuarioForm de(Usuario registro) {
        return new UsuarioForm(
                registro.getNome(),
                registro.getEmail(),
                "",
                registro.getPerfil().getPublicId(),
                registro.isAtivo());
    }
}
