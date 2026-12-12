package br.com.mirante.shared.auditoria;

import br.com.mirante.shared.security.UsuarioLogado;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import tools.jackson.databind.ObjectMapper;

/** Grava a auditoria de forma síncrona, dentro da transação de quem publicou o evento. */
@Component
class GravadorAuditoria {

    private final JdbcClient jdbc;
    private final ObjectMapper json;

    GravadorAuditoria(JdbcClient jdbc, ObjectMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @EventListener
    void gravar(RegistroAuditoria r) {
        jdbc.sql("""
                INSERT INTO auditoria (usuario_id, entidade, entidade_id, acao, alteracoes, ip)
                VALUES (?, ?, ?, ?, ?::jsonb, ?)""")
                .params(
                        usuarioId(),
                        r.entidade(),
                        r.entidadeId(),
                        r.acao().name(),
                        json.writeValueAsString(r.alteracoes()),
                        ip())
                .update();
    }

    private static Long usuarioId() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a != null && a.getPrincipal() instanceof UsuarioLogado u ? u.id() : null;
    }

    private static String ip() {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            HttpServletRequest req = attrs.getRequest();
            return req.getRemoteAddr();
        }
        return null;
    }
}
