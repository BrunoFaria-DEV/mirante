package br.com.mirante.acesso.admin;

import br.com.mirante.acesso.domain.Perfil;
import br.com.mirante.acesso.domain.Permissao;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.Set;

record PerfilForm(
        @NotBlank(message = "Informe o nome.") @Size(max = 60, message = "Use até 60 caracteres.")
        String nome,

        @Size(max = 255, message = "Use até 255 caracteres.")
        String descricao,

        Set<Permissao> permissoes) {
    PerfilForm {
        nome = nome == null ? null : nome.strip();
        permissoes = permissoes == null ? Set.of() : Set.copyOf(permissoes);
    }

    static PerfilForm novo() {
        return new PerfilForm("", "", Set.of());
    }

    static PerfilForm de(Perfil registro) {
        return new PerfilForm(registro.getNome(), registro.getDescricao(), registro.getPermissoes());
    }
}
