package br.com.mirante.ingestao.admin;

import br.com.mirante.ingestao.app.GerenciarFontes;
import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import br.com.mirante.ingestao.domain.TipoFonte;
import br.com.mirante.shared.web.Flash;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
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
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@Controller
@RequestMapping(FonteController.ROTA)
class FonteController {
    static final String ROTA = "/admin/fontes";
    private static final String VIEWS = "admin/fontes/";

    private final FonteRepository fontes;
    private final GerenciarFontes gerenciar;
    private final FonteValidator validator;

    FonteController(FonteRepository fontes, GerenciarFontes gerenciar, FonteValidator validator) {
        this.fontes = fontes;
        this.gerenciar = gerenciar;
        this.validator = validator;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('FONTE_VER')")
    String listar(Model model) {
        model.addAttribute("fontes", fontes.findAllByOrderByNome());
        return VIEWS + "lista";
    }

    @GetMapping("/novo")
    @PreAuthorize("hasAuthority('FONTE_CRIAR')")
    String novo(Model model) {
        model.addAttribute("form", FonteForm.novo());
        return mostrarForm(model, null);
    }

    @PostMapping("/novo")
    @PreAuthorize("hasAuthority('FONTE_CRIAR')")
    String criar(
            @Valid @ModelAttribute("form") FonteForm form, BindingResult erros, Model model, RedirectAttributes ra) {
        validator.validar(form, null, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, null);
        }
        gerenciar.criar(form.nome(), form.tipo(), form.descricao(), form.ativa());
        Flash.sucesso(ra, "Fonte criada com sucesso.");
        return "redirect:" + ROTA;
    }

    @GetMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('FONTE_EDITAR')")
    String editar(@PathVariable UUID id, Model model, HttpServletResponse response) {
        response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
        Fonte registro = fontes.obter(id);
        model.addAttribute("form", FonteForm.de(registro));
        return mostrarForm(model, registro);
    }

    @PostMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('FONTE_EDITAR')")
    String salvar(
            @PathVariable UUID id,
            @Valid @ModelAttribute("form") FonteForm form,
            BindingResult erros,
            Model model,
            RedirectAttributes ra) {
        Fonte registro = fontes.obter(id);
        validator.validar(form, registro, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, registro);
        }
        gerenciar.editar(id, form.nome(), form.tipo(), form.descricao(), form.ativa());
        Flash.sucesso(ra, "Fonte atualizada com sucesso.");
        return "redirect:" + ROTA;
    }

    @PostMapping("/{id}/excluir")
    @PreAuthorize("hasAuthority('FONTE_EXCLUIR')")
    String excluir(@PathVariable UUID id, RedirectAttributes ra) {
        gerenciar.excluir(id);
        Flash.sucesso(ra, "Fonte excluída com sucesso.");
        return "redirect:" + ROTA;
    }

    @PostMapping("/{id}/gerar-token")
    @PreAuthorize("hasAuthority('FONTE_EDITAR')")
    String gerarToken(@PathVariable UUID id, RedirectAttributes ra) {
        ra.addFlashAttribute("tokenGerado", gerenciar.gerarToken(id));
        return "redirect:" + ROTA + "/" + id + "/editar";
    }

    @PostMapping("/{id}/revogar-token")
    @PreAuthorize("hasAuthority('FONTE_EDITAR')")
    String revogarToken(@PathVariable UUID id, RedirectAttributes ra) {
        gerenciar.revogarToken(id);
        Flash.sucesso(ra, "Token revogado.");
        return "redirect:" + ROTA + "/" + id + "/editar";
    }

    private String mostrarForm(Model model, Fonte registro) {
        model.addAttribute("registro", registro);
        model.addAttribute("tipos", TipoFonte.values());
        model.addAttribute(
                "urlBase",
                ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString());
        return VIEWS + "form";
    }
}
