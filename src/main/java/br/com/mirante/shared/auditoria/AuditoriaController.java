package br.com.mirante.shared.auditoria;

import br.com.mirante.shared.web.Fmt;
import br.com.mirante.shared.web.Paginas;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

/** Consulta da auditoria no admin, com filtro por entidade, usuário e período. */
@Controller
@RequestMapping("/admin/auditoria")
@PreAuthorize("hasAuthority('AUDITORIA_VER')")
class AuditoriaController {

    record Linha(
            Instant criadoEm,
            String usuario,
            String entidade,
            Long entidadeId,
            String acao,
            String alteracoes,
            String ip) {}

    private final JdbcClient jdbc;
    private final Fmt.Fuso fuso;

    AuditoriaController(JdbcClient jdbc, Fmt.Fuso fuso) {
        this.jdbc = jdbc;
        this.fuso = fuso;
    }

    @GetMapping
    String listar(
            @RequestParam(required = false) String entidade,
            @RequestParam(required = false) String usuario,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Integer pagina,
            Model model) {
        Pageable p = Paginas.de(pagina, Sort.unsorted());
        StringBuilder where = new StringBuilder(" WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (entidade != null && !entidade.isBlank()) {
            where.append(" AND a.entidade = ?");
            params.add(entidade);
        }
        if (usuario != null && !usuario.isBlank()) {
            where.append(" AND (lower(u.nome) LIKE ? OR lower(u.email) LIKE ?)");
            String termo = "%" + usuario.toLowerCase() + "%";
            params.add(termo);
            params.add(termo);
        }
        if (de != null) {
            where.append(" AND a.criado_em >= ?");
            params.add(java.sql.Timestamp.from(de.atStartOfDay(fuso.zona()).toInstant()));
        }
        if (ate != null) {
            where.append(" AND a.criado_em < ?");
            params.add(java.sql.Timestamp.from(
                    ate.plusDays(1).atStartOfDay(fuso.zona()).toInstant()));
        }
        String from = " FROM auditoria a LEFT JOIN usuarios u ON u.id = a.usuario_id" + where;
        long total = jdbc.sql("SELECT count(*)" + from)
                .params(params)
                .query(Long.class)
                .single();
        List<Object> paramsPagina = new ArrayList<>(params);
        paramsPagina.add(p.getPageSize());
        paramsPagina.add(p.getOffset());
        List<Linha> linhas = jdbc.sql("SELECT a.criado_em, coalesce(u.nome, '(sistema)') AS usuario, a.entidade,"
                        + " a.entidade_id, a.acao, a.alteracoes::text AS alteracoes, a.ip" + from
                        + " ORDER BY a.criado_em DESC LIMIT ? OFFSET ?")
                .params(paramsPagina)
                .query((rs, i) -> new Linha(
                        rs.getTimestamp("criado_em").toInstant(),
                        rs.getString("usuario"),
                        rs.getString("entidade"),
                        rs.getLong("entidade_id"),
                        rs.getString("acao"),
                        rs.getString("alteracoes"),
                        rs.getString("ip")))
                .list();
        Page<Linha> pagina1 = new PageImpl<>(linhas, p, total);
        model.addAttribute("pagina", pagina1);
        model.addAttribute("entidades", List.of("Frente", "Fonte", "Usuario", "Perfil"));
        return "admin/auditoria/lista";
    }
}
