package br.com.mirante.ingestao.domain;

import br.com.mirante.shared.erro.NaoEncontradoException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.transaction.annotation.Transactional;

public interface FonteRepository extends JpaRepository<Fonte, Long> {

    Optional<Fonte> findByPublicId(UUID publicId);

    Optional<Fonte> findByNome(String nome);

    Optional<Fonte> findByTokenHashAndAtivaTrue(String tokenHash);

    List<Fonte> findAllByOrderByNome();

    @Query("select count(f) > 0 from Fonte f where lower(f.nome) = lower(?1) and (?2 is null or f.id <> ?2)")
    boolean nomeEmUso(String nome, Long ignorarId);

    @Modifying
    @Transactional
    @Query(
            value =
                    "UPDATE fontes SET ultimo_evento_em = ?2 WHERE id = ?1 AND (ultimo_evento_em IS NULL OR ultimo_evento_em < ?2)",
            nativeQuery = true)
    void marcarEvento(Long id, Instant quando);

    default Fonte obter(UUID publicId) {
        return findByPublicId(publicId).orElseThrow(() -> NaoEncontradoException.de("Fonte"));
    }
}
