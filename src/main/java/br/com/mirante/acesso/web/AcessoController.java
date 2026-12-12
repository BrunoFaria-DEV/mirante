package br.com.mirante.acesso.web;

import br.com.mirante.acesso.app.GerenciarUsuarios;
import br.com.mirante.shared.web.Flash;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Login e primeiro acesso (criação do administrador numa instalação nova). */
@Controller
class AcessoController {

    record PrimeiroAcessoForm(
            @NotBlank(message = "Informe o nome") @Size(max = 120)
            String nome,

            @NotBlank(message = "Informe o e-mail") @Email(message = "E-mail inválido") @Size(max = 160)
            String email,

            @NotBlank(message = "Informe a senha") @Size(min = 10, max = 100, message = "Use de 10 a 100 caracteres")
            String senha) {}

    private final GerenciarUsuarios usuarios;

    AcessoController(GerenciarUsuarios usuarios) {
        this.usuarios = usuarios;
    }

    @GetMapping("/")
    String inicio() {
        return "redirect:/painel";
    }

    @GetMapping("/entrar")
    String entrar() {
        return "auth/entrar";
    }

    @GetMapping("/primeiro-acesso")
    String primeiroAcesso(Model model) {
        model.addAttribute("form", new PrimeiroAcessoForm("", "", ""));
        return "auth/primeiro-acesso";
    }

    @PostMapping("/primeiro-acesso")
    String criarAdministrador(
            @Valid @ModelAttribute("form") PrimeiroAcessoForm form, BindingResult erros, RedirectAttributes ra) {
        if (erros.hasErrors()) {
            return "auth/primeiro-acesso";
        }
        usuarios.criarAdministradorInicial(form.nome().trim(), form.email(), form.senha());
        Flash.sucesso(ra, "Administrador criado. Entre com o e-mail e a senha que você acabou de definir.");
        return "redirect:/entrar";
    }
}
