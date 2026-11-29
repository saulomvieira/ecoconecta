package backend.termos.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import backend.termos.model.TermoUso;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface TermoUsoRepository extends JpaRepository<TermoUso, Long> {

    Optional<TermoUso> findFirstByAtivoTrueOrderByDataAtualizacaoDesc();

    Page<TermoUso> findAllByOrderByDataAtualizacaoDesc(Pageable pageable);
}
