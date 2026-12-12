package br.com.mirante.shared.web;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Mensagens de uma requisição para a próxima, em 4 níveis, renderizadas por {@code shared/ui :: flash}. */
public final class Flash {

    public record Mensagem(String nivel, String texto) {}

    private static final String ATRIBUTO = "flash";

    private Flash() {}

    public static void sucesso(RedirectAttributes ra, String texto) {
        ra.addFlashAttribute(ATRIBUTO, new Mensagem("success", texto));
    }

    public static void info(RedirectAttributes ra, String texto) {
        ra.addFlashAttribute(ATRIBUTO, new Mensagem("info", texto));
    }

    public static void aviso(RedirectAttributes ra, String texto) {
        ra.addFlashAttribute(ATRIBUTO, new Mensagem("warning", texto));
    }

    public static void erro(RedirectAttributes ra, String texto) {
        ra.addFlashAttribute(ATRIBUTO, new Mensagem("danger", texto));
    }
}
