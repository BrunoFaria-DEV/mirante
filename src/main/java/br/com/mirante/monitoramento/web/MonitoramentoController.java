package br.com.mirante.monitoramento.web;

import br.com.mirante.ingestao.app.CatalogoFontes;
import br.com.mirante.monitoramento.app.ArquivarSessao;
import br.com.mirante.monitoramento.app.ConsultaMonitoramento;
import br.com.mirante.monitoramento.domain.StatusSessao;
import br.com.mirante.shared.web.Flash;
import br.com.mirante.shared.web.Paginacao;
import br.com.mirante.shared.web.Paginas;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import tools.jackson.databind.ObjectMapper;

@Controller
class MonitoramentoController {
    private final ConsultaMonitoramento consulta;
    private final ArquivarSessao arquivamento;
    private final CatalogoFontes fontes;
    private final ObjectMapper json;
    private final Paginacao paginacao;

    MonitoramentoController(
            ConsultaMonitoramento consulta,
            ArquivarSessao arquivamento,
            CatalogoFontes fontes,
            ObjectMapper json,
            Paginacao paginacao) {
        this.consulta = consulta;
        this.arquivamento = arquivamento;
        this.fontes = fontes;
        this.json = json;
        this.paginacao = paginacao;
    }

    @GetMapping("/painel")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    String painel() {
        return "app/painel";
    }

    @GetMapping("/sessoes")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    String sessoes(
            @Valid @ModelAttribute("filtros") FiltrosSessoes filtros,
            BindingResult erros,
            @RequestParam(required = false) Integer pagina,
            Model model) {
        var pageable = Paginas.de(pagina, Sort.by(Sort.Direction.DESC, "ultimaAtividadeEm", "id"));
        var resultado = erros.hasErrors()
                ? Page.empty(pageable)
                : consulta.sessoes(
                        filtros.frente(),
                        filtros.fonte(),
                        filtros.status(),
                        filtros.de(),
                        filtros.ate(),
                        Boolean.TRUE.equals(filtros.incluirArquivadas()),
                        filtros.q(),
                        pageable);
        model.addAttribute("frentes", consulta.frentes());
        model.addAttribute("fontes", fontes.opcoes());
        model.addAttribute("statusDisponiveis", StatusSessao.values());
        adicionarPaginacao(model, resultado);
        return "app/sessoes";
    }

    @GetMapping("/sessoes/{id}")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    String sessao(@PathVariable UUID id, Model model) {
        var detalhe = consulta.detalhe(id);
        model.addAttribute("sessao", SessaoDados.SessaoView.de(detalhe));
        model.addAttribute("propsSessao", json.writeValueAsString(new PropsSessao(id)));
        return "app/sessao";
    }

    @PostMapping("/sessoes/{id}/arquivar")
    @PreAuthorize("hasAuthority('SESSAO_ARQUIVAR')")
    String arquivar(@PathVariable UUID id, RedirectAttributes flash) {
        arquivamento.executar(id, true);
        Flash.sucesso(flash, "Sessão arquivada.");
        return "redirect:/sessoes/" + id;
    }

    @PostMapping("/sessoes/{id}/reabrir")
    @PreAuthorize("hasAuthority('SESSAO_ARQUIVAR')")
    String reabrir(@PathVariable UUID id, RedirectAttributes flash) {
        arquivamento.executar(id, false);
        Flash.sucesso(flash, "Sessão reaberta.");
        return "redirect:/sessoes/" + id;
    }

    @GetMapping("/historico")
    @PreAuthorize("hasAuthority('SESSAO_VER')")
    String historico(
            @Valid @ModelAttribute("filtros") FiltrosHistorico filtros,
            BindingResult erros,
            @RequestParam(required = false) Integer pagina,
            Model model) {
        var pageable = Paginas.de(pagina, Sort.unsorted());
        var resultado = erros.hasErrors()
                ? Page.empty(pageable)
                : consulta.historico(
                        filtros.q(),
                        filtros.ferramenta(),
                        filtros.tipo(),
                        filtros.frente(),
                        filtros.de(),
                        filtros.ate(),
                        pageable);
        model.addAttribute("frentes", consulta.frentes());
        model.addAttribute("tipos", TipoEventoView.OPCOES);
        model.addAttribute("rotulos", TipoEventoView.ROTULOS);
        adicionarPaginacao(model, resultado);
        return "app/historico";
    }

    private void adicionarPaginacao(Model model, Page<?> pagina) {
        model.addAttribute("pagina", pagina);
        if (pagina.hasPrevious()) {
            model.addAttribute("anterior", paginacao.url(pagina.getNumber() - 1));
        }
        if (pagina.hasNext()) {
            model.addAttribute("proxima", paginacao.url(pagina.getNumber() + 1));
        }
    }

    private record PropsSessao(UUID id) {}
}
