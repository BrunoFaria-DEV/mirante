package br.com.mirante.acesso.domain;

import br.com.mirante.shared.erro.NaoEncontradoException;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    @Query("select u from Usuario u where lower(u.email) = lower(?1)")
    Optional<Usuario> findByEmail(String email);

    Optional<Usuario> findByPublicId(UUID publicId);

    @Query("select u from Usuario u where (?1 is null or lower(u.nome) like lower(concat('%', ?1, '%'))"
            + " or lower(u.email) like lower(concat('%', ?1, '%')))")
    Page<Usuario> buscar(String termo, Pageable pageable);

    @Query("select count(u) > 0 from Usuario u where lower(u.email) = lower(?1) and (?2 is null or u.id <> ?2)")
    boolean emailEmUso(String email, Long ignorarId);

    default Usuario obter(UUID publicId) {
        return findByPublicId(publicId).orElseThrow(() -> NaoEncontradoException.de("Usuário"));
    }
}
