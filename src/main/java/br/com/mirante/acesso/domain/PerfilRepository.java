package br.com.mirante.acesso.domain;

import br.com.mirante.shared.erro.NaoEncontradoException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface PerfilRepository extends JpaRepository<Perfil, Long> {

    Optional<Perfil> findByPublicId(UUID publicId);

    Optional<Perfil> findByNome(String nome);

    List<Perfil> findAllByOrderByNome();

    @Query("select count(p) > 0 from Perfil p where lower(p.nome) = lower(?1) and (?2 is null or p.id <> ?2)")
    boolean nomeEmUso(String nome, Long ignorarId);

    default Perfil obter(UUID publicId) {
        return findByPublicId(publicId).orElseThrow(() -> NaoEncontradoException.de("Perfil"));
    }
}
