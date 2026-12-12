package br.com.mirante.ingestao.admin;

import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.TipoFonte;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

record FonteForm(
        @NotBlank(message = "Informe o nome.") @Size(max = 60, message = "Use até 60 caracteres.")
        String nome,

        @NotNull(message = "Selecione o tipo.") TipoFonte tipo,

        @Size(max = 255, message = "Use até 255 caracteres.")
        String descricao,

        boolean ativa) {
    FonteForm {
        nome = nome == null ? null : nome.strip();
    }

    static FonteForm novo() {
        return new FonteForm("", TipoFonte.GENERICO, "", true);
    }

    static FonteForm de(Fonte registro) {
        return new FonteForm(registro.getNome(), registro.getTipo(), registro.getDescricao(), registro.isAtiva());
    }
}
