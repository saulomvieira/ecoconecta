package backend.auth.repository;
import backend.auth.model.RecuperacaoSenha;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;
public interface RecuperacaoSenhaRepository extends JpaRepository<RecuperacaoSenha,Long> {
    Optional<RecuperacaoSenha> findByTokenHashAndUtilizadoFalse(String tokenHash);

    @Modifying
    @Query("DELETE FROM RecuperacaoSenha r WHERE r.usuario.id = :usuarioId")
    int excluirDoUsuario(@Param("usuarioId") Long usuarioId);
}
