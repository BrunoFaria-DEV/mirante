package br.com.mirante.monitoramento.admin;

import br.com.mirante.monitoramento.domain.Frente;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

record FrenteForm(
        @NotBlank(message = "Informe o nome.") @Size(max = 80, message = "Use até 80 caracteres.")
        String nome,

        @Size(max = 255, message = "Use até 255 caracteres.")
        String descricao,

        @NotBlank(message = "Informe a cor.")
        @Pattern(regexp = "#[0-9a-fA-F]{6}", message = "Informe uma cor no formato #rrggbb.")
        String cor,

        @Size(max = 500, message = "Use até 500 caracteres.")
        String padraoDiretorio,

        @NotNull(message = "Informe a ordem.") Integer ordem) {
    FrenteForm {
        nome = nome == null ? null : nome.strip();
    }

    static FrenteForm novo() {
        return new FrenteForm("", "", "#2f6f4f", "", 0);
    }

    static FrenteForm de(Frente registro) {
        return new FrenteForm(
                registro.getNome(),
                registro.getDescricao(),
                registro.getCor(),
                registro.getPadraoDiretorio(),
                registro.getOrdem());
    }
}
