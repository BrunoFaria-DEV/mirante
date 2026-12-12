package br.com.mirante.acesso.app;

import br.com.mirante.acesso.domain.Perfil;
import br.com.mirante.acesso.domain.PerfilRepository;
import br.com.mirante.acesso.domain.Permissao;
import br.com.mirante.shared.auditoria.Auditor;
import br.com.mirante.shared.erro.RegraNegocioException;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Perfis e suas permissões, com auditoria. Perfis do sistema não podem ser excluídos. */
@Service
public class GerenciarPerfis {

    private final PerfilRepository perfis;
    private final Auditor auditor;

    GerenciarPerfis(PerfilRepository perfis, Auditor auditor) {
        this.perfis = perfis;
        this.auditor = auditor;
    }

    @Transactional
    public Perfil criar(String nome, String descricao, Set<Permissao> permissoes) {
        Perfil p = new Perfil(nome);
        p.atualizar(nome, descricao, permissoes);
        perfis.save(p);
        auditor.criacao(p);
        return p;
    }

    @Transactional
    public void editar(UUID id, String nome, String descricao, Set<Permissao> permissoes) {
        Perfil p = perfis.obter(id);
        if (p.isSistema()
                && "Administrador".equals(p.getNome())
                && !permissoes.containsAll(Set.of(Permissao.values()))) {
            throw new RegraNegocioException("O perfil Administrador precisa manter todas as permissões.");
        }
        var antes = p.camposAuditados();
        p.atualizar(p.isSistema() ? p.getNome() : nome, descricao, permissoes);
        auditor.alteracao(antes, p);
    }

    @Transactional
    public void excluir(UUID id) {
        Perfil p = perfis.obter(id);
        if (p.isSistema()) {
            throw new RegraNegocioException("Perfis do sistema não podem ser excluídos.");
        }
        auditor.exclusao(p);
        perfis.delete(p);
        perfis.flush();
    }
}
