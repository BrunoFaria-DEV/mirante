package br.com.mirante.monitoramento.domain;

import br.com.mirante.shared.erro.NaoEncontradoException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface FrenteRepository extends JpaRepository<Frente, Long> {

    Optional<Frente> findByPublicId(UUID publicId);

    List<Frente> findAllByOrderByOrdemAscNomeAsc();

    @Query("select f from Frente f where f.padraoDiretorio is not null order by length(f.padraoDiretorio) desc")
    List<Frente> comPadrao();

    @Query("select count(f) > 0 from Frente f where lower(f.nome) = lower(?1) and (?2 is null or f.id <> ?2)")
    boolean nomeEmUso(String nome, Long ignorarId);

    default Frente obter(UUID publicId) {
        return findByPublicId(publicId).orElseThrow(() -> NaoEncontradoException.de("Frente"));
    }
}
