package br.com.mirante.acesso.admin;

import br.com.mirante.acesso.app.GerenciarUsuarios;
import br.com.mirante.acesso.domain.PerfilRepository;
import br.com.mirante.acesso.domain.Usuario;
import br.com.mirante.acesso.domain.UsuarioRepository;
import br.com.mirante.shared.security.UsuarioLogado;
import br.com.mirante.shared.web.Flash;
import br.com.mirante.shared.web.Paginas;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
@RequestMapping(UsuarioController.ROTA)
class UsuarioController {
    static final String ROTA = "/admin/usuarios";
    private static final String VIEWS = "admin/usuarios/";

    private final UsuarioRepository usuarios;
    private final GerenciarUsuarios gerenciar;
    private final UsuarioValidator validator;
    private final PerfilRepository perfis;
    private final CriarUsuario criacao;

    UsuarioController(
            UsuarioRepository usuarios,
            GerenciarUsuarios gerenciar,
            UsuarioValidator validator,
            PerfilRepository perfis,
            CriarUsuario criacao) {
        this.usuarios = usuarios;
        this.gerenciar = gerenciar;
        this.validator = validator;
        this.perfis = perfis;
        this.criacao = criacao;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('USUARIO_VER')")
    String listar(
            @RequestParam(defaultValue = "") String busca,
            @RequestParam(required = false) Integer pagina,
            Model model) {
        model.addAttribute("busca", busca);
        model.addAttribute("pagina", usuarios.buscar(busca.strip(), Paginas.de(pagina, Sort.by("nome", "id"))));
        return VIEWS + "lista";
    }

    @GetMapping("/novo")
    @PreAuthorize("hasAuthority('USUARIO_CRIAR')")
    String novo(Model model) {
        model.addAttribute("form", UsuarioForm.novo());
        return mostrarForm(model, null);
    }

    @PostMapping("/novo")
    @PreAuthorize("hasAuthority('USUARIO_CRIAR')")
    String criar(
            @Valid @ModelAttribute("form") UsuarioForm form,
            BindingResult erros,
            @AuthenticationPrincipal UsuarioLogado editor,
            Model model,
            RedirectAttributes ra) {
        validator.validar(form, null, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, null);
        }
        criacao.executar(form, editor.id());
        Flash.sucesso(ra, "Usuário criado com sucesso.");
        return "redirect:" + ROTA;
    }

    @GetMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('USUARIO_EDITAR')")
    String editar(@PathVariable UUID id, Model model) {
        Usuario registro = usuarios.obter(id);
        model.addAttribute("form", UsuarioForm.de(registro));
        return mostrarForm(model, registro);
    }

    @PostMapping("/{id}/editar")
    @PreAuthorize("hasAuthority('USUARIO_EDITAR')")
    String salvar(
            @PathVariable UUID id,
            @Valid @ModelAttribute("form") UsuarioForm form,
            BindingResult erros,
            @AuthenticationPrincipal UsuarioLogado editor,
            Model model,
            RedirectAttributes ra) {
        Usuario registro = usuarios.obter(id);
        validator.validar(form, registro, erros);
        if (erros.hasErrors()) {
            return mostrarForm(model, registro);
        }
        gerenciar.editar(id, form.nome(), form.email(), form.ativo(), form.perfil(), form.senha(), editor.id());
        Flash.sucesso(ra, "Usuário atualizado com sucesso.");
        return "redirect:" + ROTA;
    }

    @PostMapping("/{id}/excluir")
    @PreAuthorize("hasAuthority('USUARIO_EXCLUIR')")
    String excluir(@PathVariable UUID id, @AuthenticationPrincipal UsuarioLogado editor, RedirectAttributes ra) {
        gerenciar.excluir(id, editor.id());
        Flash.sucesso(ra, "Usuário excluído com sucesso.");
        return "redirect:" + ROTA;
    }

    private String mostrarForm(Model model, Usuario registro) {
        model.addAttribute("registro", registro);
        model.addAttribute("perfis", perfis.findAllByOrderByNome());
        return VIEWS + "form";
    }
}
