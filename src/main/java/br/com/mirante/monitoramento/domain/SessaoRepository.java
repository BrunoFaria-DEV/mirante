package br.com.mirante.monitoramento.domain;

import br.com.mirante.shared.erro.NaoEncontradoException;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SessaoRepository extends JpaRepository<Sessao, Long> {

    @EntityGraph(attributePaths = "frente")
    Optional<Sessao> findByPublicId(UUID publicId);

    /** Trava a sessão até o fim da transação: eventos da mesma sessão são aplicados um de cada vez. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Sessao s where s.fonteId = ?1 and s.idExterno = ?2")
    Optional<Sessao> travar(Long fonteId, String idExterno);

    /** Sessões do painel: não arquivadas e com atividade desde {@code desde}, ou ainda não encerradas. */
    @EntityGraph(attributePaths = "frente")
    @Query("select s from Sessao s where s.arquivada = false and (s.ultimaAtividadeEm >= ?1 or s.status in ?2)"
            + " order by s.ultimaAtividadeEm desc")
    List<Sessao> doPainel(Instant desde, Collection<StatusSessao> statusVivos);

    @EntityGraph(attributePaths = "frente")
    @Query("select s from Sessao s left join s.frente f where"
            + " (?1 is null or f.publicId = ?1)"
            + " and (?2 is null or s.fonteId = ?2)"
            + " and (?3 is null or s.status = ?3)"
            + " and (?4 is null or s.ultimaAtividadeEm >= ?4)"
            + " and (?5 is null or s.ultimaAtividadeEm < ?5)"
            + " and (?6 = true or s.arquivada = false)"
            + " and (?7 is null or lower(coalesce(s.titulo, '')) like lower(concat('%', ?7, '%'))"
            + "      or lower(coalesce(s.diretorio, '')) like lower(concat('%', ?7, '%')))")
    Page<Sessao> buscar(
            UUID frente,
            Long fonteId,
            StatusSessao status,
            Instant de,
            Instant ate,
            boolean incluirArquivadas,
            String termo,
            Pageable pageable);

    /** Sessões sem eventos há tempo demais viram INATIVA (encerradas e já inativas ficam como estão). */
    @Modifying
    @Query("update Sessao s set s.status = br.com.mirante.monitoramento.domain.StatusSessao.INATIVA, s.updatedAt = ?3"
            + " where s.status in ?2 and s.ultimaAtividadeEm < ?1")
    int marcarInativas(Instant limite, Collection<StatusSessao> statusVivos, Instant agora);

    @Query("select s.publicId from Sessao s where s.status = br.com.mirante.monitoramento.domain.StatusSessao.INATIVA"
            + " and s.updatedAt >= ?1")
    List<UUID> inativadasDesde(Instant desde);

    default Sessao obter(UUID publicId) {
        return findByPublicId(publicId).orElseThrow(() -> NaoEncontradoException.de("Sessão"));
    }
}
