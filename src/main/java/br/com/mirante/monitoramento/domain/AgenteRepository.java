package br.com.mirante.monitoramento.domain;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AgenteRepository extends JpaRepository<Agente, Long> {

    Optional<Agente> findBySessaoIdAndIdExterno(Long sessaoId, String idExterno);

    @EntityGraph(attributePaths = "agentePai")
    @Query("select a from Agente a where a.sessao.id = ?1 order by a.iniciadoEm")
    List<Agente> daSessao(Long sessaoId);

    @Query("select a from Agente a where a.sessao.id in ?1 order by a.iniciadoEm")
    List<Agente> dasSessoes(List<Long> sessaoIds);
}
