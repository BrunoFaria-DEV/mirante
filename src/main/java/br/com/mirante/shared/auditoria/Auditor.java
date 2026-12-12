package br.com.mirante.shared.auditoria;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publica os registros de auditoria. Uso nos casos de uso:
 * <pre>
 * var antes = entidade.camposAuditados();
 * ... altera ...
 * auditor.alteracao(antes, entidade);
 * </pre>
 */
@Component
public class Auditor {

    private final ApplicationEventPublisher eventos;

    public Auditor(ApplicationEventPublisher eventos) {
        this.eventos = eventos;
    }

    public void criacao(Auditavel entidade) {
        publicar(entidade, AcaoAuditoria.CRIACAO, entidade.camposAuditados());
    }

    public void exclusao(Auditavel entidade) {
        publicar(entidade, AcaoAuditoria.EXCLUSAO, entidade.camposAuditados());
    }

    /** Grava só os campos que mudaram, no formato {@code {"campo": {"de": x, "para": y}}}. */
    public void alteracao(Map<String, Object> antes, Auditavel depois) {
        Map<String, Object> diferencas = new LinkedHashMap<>();
        depois.camposAuditados().forEach((campo, novo) -> {
            Object velho = antes.get(campo);
            if (!Objects.equals(velho, novo)) {
                Map<String, Object> par = new LinkedHashMap<>();
                par.put("de", velho);
                par.put("para", novo);
                diferencas.put(campo, par);
            }
        });
        if (!diferencas.isEmpty()) {
            publicar(depois, AcaoAuditoria.ALTERACAO, diferencas);
        }
    }

    /** Registra a execução de um comando local (o que rodou e o resultado). */
    public void execucao(String entidade, Long id, Map<String, Object> dados) {
        eventos.publishEvent(new RegistroAuditoria(entidade, id, AcaoAuditoria.EXECUCAO, dados));
    }

    private void publicar(Auditavel e, AcaoAuditoria acao, Map<String, Object> dados) {
        eventos.publishEvent(new RegistroAuditoria(e.entidadeAuditoria(), e.getId(), acao, dados));
    }
}
