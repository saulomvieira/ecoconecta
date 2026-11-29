package backend.residuos.repository;

import backend.residuos.model.Residuo;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.Lock;
import java.util.Optional;

import java.util.List;

public interface ResiduoRepository extends JpaRepository<Residuo, Long>,
        JpaSpecificationExecutor<Residuo> {

    List<Residuo> findByUsuarioId(Long usuarioId);

    List<Residuo> findByRegiaoIgnoreCase(String regiao);

    List<Residuo> findByUsuarioAtivoTrueOrderByIdDesc();

    List<Residuo> findByRegiaoIgnoreCaseAndUsuarioAtivoTrue(String regiao);


    @Query(value = """
            SELECT
                TO_CHAR(data_cadastro, 'YYYY-MM') AS mes,
                COUNT(*) AS total
            FROM residuos
            WHERE data_cadastro IS NOT NULL
            GROUP BY TO_CHAR(data_cadastro, 'YYYY-MM')
            ORDER BY mes
            """, nativeQuery = true)
    List<Object[]> contarResiduosPorMes();

    List<Residuo> findTop10ByDataCadastroIsNotNullOrderByDataCadastroDesc();

    @Query("SELECT DISTINCT r.categoria FROM Residuo r WHERE r.usuario.ativo = true ORDER BY r.categoria")
    List<String> listarCategoriasDoFeed();

    @Query("SELECT DISTINCT r.regiao FROM Residuo r WHERE r.usuario.ativo = true ORDER BY r.regiao")
    List<String> listarRegioesDoFeed();

    @Query("SELECT DISTINCT r.categoria FROM Residuo r ORDER BY r.categoria")
    List<String> listarCategorias();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT r FROM Residuo r WHERE r.id = :id")
    Optional<Residuo> buscarPorIdComBloqueio(@Param("id") Long id);

}
