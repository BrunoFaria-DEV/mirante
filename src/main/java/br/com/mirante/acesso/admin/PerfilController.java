package br.com.mirante.acesso.admin;

import br.com.mirante.acesso.app.GerenciarPerfis;
import br.com.mirante.acesso.domain.Perfil;
import br.com.mirante.acesso.domain.PerfilRepository;
import br.com.mirante.acesso.domain.Permissao;
import br.com.mirante.shared.web.Flash;
import jakarta.validation.Valid;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.UUID;
import java.util.stream.Collectors;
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
@RequestMapping(PerfilController.ROTA)
class PerfilController {
    static final String ROTA = "/admin/perfis";
    private static final String VIEWS = "admin/perfis/";

    private final PerfilRepository perfis;
    private final GerenciarPerfis gerenciar;
    private final PerfilValidator validator;

    PerfilController(PerfilRepository perfis, GerenciarPerfis gerenciar, PerfilValidator validator) {
        this.perfis = perfis;
        this.gerenciar = gerenciar;
        this.validator = validator;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('PERFIL_VER')")
    String listar(Model model) {
        model.addAttribute("perfis", perfis.findAllByOrderByNome());
        return VIEWS + "lista";
    }

    @GetMapping("/novo")
    @PreAuthorize("hasAuthority('PERFIL_CRIAR')")
    String novo(Model model) {
        model.addAttribute("form", PerfilForm.novo());
        return mostrarForm(model, null);
    }

    @PostMapping("/novo")
    @PreAuthorize("hasAuthority('PERFIL_CRIAR')")
    String criar(
            @Valid @ModelAttribute("form") PerfilForm form, BindingResult erros, Model model, RedirectAttributes ra) {
        validator.validar(form, null, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, null);
        }
        gerenciar.criar(form.nome(), form.descricao(), form.permissoes());
        Flash.sucesso(ra, "Perfil criado com sucesso.");
        return "redirect:" + ROTA;
    }

    @GetMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('PERFIL_EDITAR')")
    String editar(@PathVariable UUID id, Model model) {
        Perfil registro = perfis.obter(id);
        model.addAttribute("form", PerfilForm.de(registro));
        return mostrarForm(model, registro);
    }

    @PostMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('PERFIL_EDITAR')")
    String salvar(
            @PathVariable UUID id,
            @Valid @ModelAttribute("form") PerfilForm form,
            BindingResult erros,
            Model model,
            RedirectAttributes ra) {
        Perfil registro = perfis.obter(id);
        validator.validar(form, registro, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, registro);
        }
        gerenciar.editar(id, form.nome(), form.descricao(), form.permissoes());
        Flash.sucesso(ra, "Perfil atualizado com sucesso.");
        return "redirect:" + ROTA;
    }

    @PostMapping("/{id}/excluir")
    @PreAuthorize("hasAuthority('PERFIL_EXCLUIR')")
    String excluir(@PathVariable UUID id, RedirectAttributes ra) {
        gerenciar.excluir(id);
        Flash.sucesso(ra, "Perfil excluído com sucesso.");
        return "redirect:" + ROTA;
    }

    private String mostrarForm(Model model, Perfil registro) {
        model.addAttribute("registro", registro);
        model.addAttribute(
                "grupos",
                Arrays.stream(Permissao.values())
                        .collect(Collectors.groupingBy(Permissao::getGrupo, LinkedHashMap::new, Collectors.toList())));
        return VIEWS + "form";
    }
}
