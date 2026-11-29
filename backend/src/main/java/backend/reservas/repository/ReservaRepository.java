package backend.reservas.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;
import jakarta.persistence.LockModeType;

public interface ReservaRepository extends JpaRepository<Reserva, Long> {

    boolean existsByUsuarioIdAndResiduoIdAndStatus(
            Long usuarioId,
            Long residuoId,
            StatusReserva status
    );

    boolean existsByResiduoIdAndStatusIn(
            Long residuoId,
            Collection<StatusReserva> status
    );

    long countByUsuarioIdAndStatusInAndDataReservaGreaterThanEqualAndDataReservaLessThan(
            Long usuarioId,
            Collection<StatusReserva> status,
            LocalDateTime inicio,
            LocalDateTime fim
    );

    boolean existsByResiduoIdAndStatus(
            Long residuoId,
            StatusReserva status
    );

    List<Reserva> findByStatusIn(Collection<StatusReserva> status);

    List<Reserva> findByResiduoIdInAndStatusIn(
            Collection<Long> residuoIds,
            Collection<StatusReserva> status
    );

    Page<Reserva> findByUsuarioId(Long usuarioId, Pageable pageable);

    Page<Reserva> findByUsuarioIdAndStatus(Long usuarioId, StatusReserva status, Pageable pageable);

    @Query("SELECT r.status, COUNT(r) FROM Reserva r WHERE r.usuario.id = :usuarioId GROUP BY r.status")
    List<Object[]> contarPorStatusDoUsuario(@Param("usuarioId") Long usuarioId);

    List<Reserva> findByResiduoUsuarioIdAndResiduoIdInAndStatusIn(
            Long usuarioId,
            Collection<Long> residuoIds,
            Collection<StatusReserva> status
    );

    List<Reserva> findByResiduoUsuarioIdAndStatusInOrderByDataReservaDesc(
            Long usuarioId,
            Collection<StatusReserva> status
    );

    boolean existsByResiduoId(Long residuoId);

    List<Reserva> findByUsuarioIdAndStatus(Long usuarioId, StatusReserva status);

    long countByStatus(StatusReserva status);

    List<Reserva> findTop10ByOrderByDataReservaDesc();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Reserva r WHERE r.id = :id")
    Optional<Reserva> buscarPorIdComBloqueio(@Param("id") Long id);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Reserva r
            SET r.status = :expirada
            WHERE r.status = :ativa AND r.dataExpiracao <= :agora
            """)
    int expirarVencidas(
            @Param("ativa") StatusReserva ativa,
            @Param("expirada") StatusReserva expirada,
            @Param("agora") LocalDateTime agora
    );

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE Reserva r
            SET r.status = :cancelada
            WHERE r.status = :ativa
              AND (r.usuario.id = :usuarioId
                   OR r.residuo.id IN (
                       SELECT x.id FROM Residuo x WHERE x.usuario.id = :usuarioId))
            """)
    int cancelarAtivasDoUsuario(
            @Param("usuarioId") Long usuarioId,
            @Param("ativa") StatusReserva ativa,
            @Param("cancelada") StatusReserva cancelada
    );
}
