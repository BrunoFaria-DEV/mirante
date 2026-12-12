package br.com.mirante.monitoramento.app;

import br.com.mirante.monitoramento.domain.Frente;
import br.com.mirante.monitoramento.domain.FrenteRepository;
import br.com.mirante.shared.auditoria.Auditor;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class GerenciarFrentes {
    private final FrenteRepository frentes;
    private final Auditor auditor;
    private final JdbcClient jdbc;

    GerenciarFrentes(FrenteRepository frentes, Auditor auditor, JdbcClient jdbc) {
        this.frentes = frentes;
        this.auditor = auditor;
        this.jdbc = jdbc;
    }

    @Transactional
    public void criar(String nome, String descricao, String cor, String padraoDiretorio, int ordem) {
        Frente registro = new Frente(nome);
        registro.atualizar(nome, descricao, cor, padraoDiretorio, ordem);
        frentes.save(registro);
        auditor.criacao(registro);
        associarSessoes(registro);
    }

    @Transactional
    public void editar(UUID id, String nome, String descricao, String cor, String padraoDiretorio, int ordem) {
        Frente registro = frentes.obter(id);
        var antes = registro.camposAuditados();
        registro.atualizar(nome, descricao, cor, padraoDiretorio, ordem);
        auditor.alteracao(antes, registro);
        associarSessoes(registro);
    }

    @Transactional
    public void excluir(UUID id) {
        Frente registro = frentes.obter(id);
        auditor.exclusao(registro);
        frentes.delete(registro);
        frentes.flush();
    }

    private void associarSessoes(Frente frente) {
        if (frente.getPadraoDiretorio() != null) {
            jdbc.sql("""
                    UPDATE sessoes
                    SET frente_id = ?, updated_at = now()
                    WHERE frente_id IS NULL AND starts_with(diretorio, ?)
                    """).params(frente.getId(), frente.getPadraoDiretorio()).update();
        }
    }
}
