package br.com.mirante.ingestao.app;

import br.com.mirante.ingestao.domain.Fonte;
import br.com.mirante.ingestao.domain.FonteRepository;
import br.com.mirante.ingestao.domain.TipoFonte;
import br.com.mirante.shared.auditoria.Auditor;
import br.com.mirante.shared.erro.NaoEncontradoException;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GerenciarFontes {
    private final FonteRepository fontes;
    private final Auditor auditor;
    private final JdbcClient jdbc;

    GerenciarFontes(FonteRepository fontes, Auditor auditor, JdbcClient jdbc) {
        this.fontes = fontes;
        this.auditor = auditor;
        this.jdbc = jdbc;
    }

    @Transactional
    public void criar(String nome, TipoFonte tipo, String descricao, boolean ativa) {
        Fonte registro = new Fonte(nome, tipo, descricao);
        registro.atualizar(nome, tipo, descricao, ativa);
        fontes.save(registro);
        auditor.criacao(registro);
    }

    @Transactional
    public void editar(UUID id, String nome, TipoFonte tipo, String descricao, boolean ativa) {
        Fonte registro = travarFonte(id);
        var antes = registro.camposAuditados();
        registro.atualizar(nome, tipo, descricao, ativa);
        auditor.alteracao(antes, registro);
    }

    @Transactional
    public void excluir(UUID id) {
        Fonte registro = travarFonte(id);
        auditor.exclusao(registro);
        fontes.delete(registro);
        fontes.flush();
    }

    @Transactional
    public String gerarToken(UUID id) {
        Fonte fonte = travarFonte(id);
        var antes = fonte.camposAuditados();
        String token = fonte.gerarToken();
        auditor.alteracao(antes, fonte);
        return token;
    }

    @Transactional
    public void revogarToken(UUID id) {
        Fonte fonte = travarFonte(id);
        var antes = fonte.camposAuditados();
        fonte.revogarToken();
        auditor.alteracao(antes, fonte);
    }

    private Fonte travarFonte(UUID publicId) {
        Long id = jdbc.sql("SELECT id FROM fontes WHERE public_id = ? FOR NO KEY UPDATE")
                .param(publicId)
                .query(Long.class)
                .optional()
                .orElseThrow(() -> NaoEncontradoException.de("Fonte"));
        return fontes.findById(id).orElseThrow(() -> NaoEncontradoException.de("Fonte"));
    }
}
