package backend.usuarios.repository;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import backend.usuarios.model.Usuario;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long>,
        JpaSpecificationExecutor<Usuario> {

    boolean existsByEmail(String email);

    Optional<Usuario> findByEmail(String email);

    long countByAtivoTrue();

    long countByPerfil(backend.usuarios.model.Perfil perfil);
}
