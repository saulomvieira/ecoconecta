package backend.auth.repository;

import backend.auth.model.ConfirmacaoEmail;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ConfirmacaoEmailRepository extends JpaRepository<ConfirmacaoEmail, Long> {

    Optional<ConfirmacaoEmail> findByTokenHashAndUtilizadoFalse(String tokenHash);

    Optional<ConfirmacaoEmail> findFirstByUsuarioIdOrderByCriadoEmDesc(Long usuarioId);

    @Modifying
    @Query("DELETE FROM ConfirmacaoEmail c WHERE c.usuario.id = :usuarioId")
    int excluirDoUsuario(@Param("usuarioId") Long usuarioId);
}
