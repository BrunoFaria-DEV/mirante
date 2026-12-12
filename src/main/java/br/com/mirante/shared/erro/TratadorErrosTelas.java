package br.com.mirante.shared.erro;

import br.com.mirante.shared.web.Flash;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Erros das telas (controllers {@code @Controller}). Regra de negócio e "registro em uso" voltam para a
 * página anterior com flash; não encontrado e acesso negado mostram páginas próprias.
 */
@ControllerAdvice(annotations = Controller.class)
@Order(Ordered.LOWEST_PRECEDENCE)
public class TratadorErrosTelas {

    private static final Logger log = LoggerFactory.getLogger(TratadorErrosTelas.class);

    @ExceptionHandler(NaoEncontradoException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String naoEncontrado() {
        return "error/404";
    }

    @ExceptionHandler(AcessoNegadoException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String acessoNegado() {
        return "error/403";
    }

    @ExceptionHandler(RegraNegocioException.class)
    public String regraNegocio(RegraNegocioException e, HttpServletRequest req, RedirectAttributes ra) {
        Flash.aviso(ra, e.getMessage());
        return "redirect:" + voltar(req);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public String integridade(DataIntegrityViolationException e, HttpServletRequest req, RedirectAttributes ra) {
        if (!Erros.registroEmUso(e)) {
            log.error("Violação de integridade em {}", req.getRequestURI(), e);
            Flash.erro(ra, "Não foi possível salvar: os dados conflitam com outro registro.");
        } else {
            Flash.aviso(ra, "Este registro está em uso e não pode ser excluído.");
        }
        return "redirect:" + voltar(req);
    }

    /** Volta para a listagem da área (nunca para um destino externo: evita open redirect). */
    private static String voltar(HttpServletRequest req) {
        String uri = req.getRequestURI();
        int corte = uri.indexOf('/', 1);
        if (uri.startsWith("/admin/")) {
            int segunda = uri.indexOf('/', "/admin/".length());
            return segunda > 0 ? uri.substring(0, segunda) : uri;
        }
        return corte > 0 ? uri.substring(0, corte) : "/";
    }
}
