package br.com.mirante.monitoramento.admin;

import br.com.mirante.monitoramento.app.GerenciarFrentes;
import br.com.mirante.monitoramento.domain.Frente;
import br.com.mirante.monitoramento.domain.FrenteRepository;
import br.com.mirante.shared.web.Flash;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping(FrenteController.ROTA)
class FrenteController {
    static final String ROTA = "/admin/frentes";
    private static final String VIEWS = "admin/frentes/";

    private final FrenteRepository frentes;
    private final GerenciarFrentes gerenciar;
    private final FrenteValidator validator;

    FrenteController(FrenteRepository frentes, GerenciarFrentes gerenciar, FrenteValidator validator) {
        this.frentes = frentes;
        this.gerenciar = gerenciar;
        this.validator = validator;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('FRENTE_VER')")
    String listar(Model model) {
        model.addAttribute("frentes", frentes.findAllByOrderByOrdemAscNomeAsc());
        return VIEWS + "lista";
    }

    @GetMapping("/novo")
    @PreAuthorize("hasAuthority('FRENTE_CRIAR')")
    String novo(Model model) {
        model.addAttribute("form", FrenteForm.novo());
        return mostrarForm(model, null);
    }

    @PostMapping("/novo")
    @PreAuthorize("hasAuthority('FRENTE_CRIAR')")
    String criar(
            @Valid @ModelAttribute("form") FrenteForm form, BindingResult erros, Model model, RedirectAttributes ra) {
        validator.validar(form, null, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, null);
        }
        gerenciar.criar(form.nome(), form.descricao(), form.cor(), form.padraoDiretorio(), form.ordem());
        Flash.sucesso(ra, "Frente criada com sucesso.");
        return "redirect:" + ROTA;
    }

    @GetMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('FRENTE_EDITAR')")
    String editar(@PathVariable UUID id, Model model) {
        Frente registro = frentes.obter(id);
        model.addAttribute("form", FrenteForm.de(registro));
        return mostrarForm(model, registro);
    }

    @PostMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('FRENTE_EDITAR')")
    String salvar(
            @PathVariable UUID id,
            @Valid @ModelAttribute("form") FrenteForm form,
            BindingResult erros,
            Model model,
            RedirectAttributes ra) {
        Frente registro = frentes.obter(id);
        validator.validar(form, registro, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, registro);
        }
        gerenciar.editar(id, form.nome(), form.descricao(), form.cor(), form.padraoDiretorio(), form.ordem());
        Flash.sucesso(ra, "Frente atualizada com sucesso.");
        return "redirect:" + ROTA;
    }

    @PostMapping("/{id}/excluir")
    @PreAuthorize("hasAuthority('FRENTE_EXCLUIR')")
    String excluir(@PathVariable UUID id, RedirectAttributes ra) {
        gerenciar.excluir(id);
        Flash.sucesso(ra, "Frente excluída com sucesso.");
        return "redirect:" + ROTA;
    }

    private String mostrarForm(Model model, Frente registro) {
        model.addAttribute("registro", registro);

        return VIEWS + "form";
    }
}
