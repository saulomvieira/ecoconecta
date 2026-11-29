package backend.residuos.repository;

import backend.comum.TextoBusca;
import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;
import backend.residuos.model.Residuo;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.CriteriaQuery;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import org.springframework.data.jpa.domain.Specification;

public final class ResiduoFiltros {

    private ResiduoFiltros() {}

    public static Specification<Residuo> todos() {
        return (root, query, cb) -> cb.conjunction();
    }

    public static Specification<Residuo> deDonosAtivos() {
        return (root, query, cb) -> cb.isTrue(root.get("usuario").get("ativo"));
    }

    public static Specification<Residuo> doUsuario(Long usuarioId) {
        return (root, query, cb) -> cb.equal(root.get("usuario").get("id"), usuarioId);
    }

    public static Specification<Residuo> nomeContem(String busca) {
        String termo = TextoBusca.normalizar(busca);
        if (termo.isEmpty()) return todos();
        return (root, query, cb) -> cb.like(
                TextoBusca.semAcento(cb, root.get("nome")), TextoBusca.contem(termo), '\\');
    }

    public static Specification<Residuo> daCategoria(String categoria) {
        if (categoria == null || categoria.isBlank()) return todos();
        String valor = categoria.trim().toLowerCase(java.util.Locale.ROOT);
        return (root, query, cb) -> cb.equal(cb.lower(root.get("categoria")), valor);
    }

    public static Specification<Residuo> daRegiao(String regiao) {
        if (regiao == null || regiao.isBlank()) return todos();
        String valor = TextoBusca.normalizar(regiao);
        return (root, query, cb) -> cb.equal(TextoBusca.semAcento(cb, root.get("regiao")), valor);
    }

    public static Specification<Residuo> comSituacao(String situacao) {
        if (situacao == null || situacao.isBlank()) return todos();
        return switch (situacao) {
            case "COLETADO" -> (root, query, cb) -> cb.exists(reservas(root, query, cb, StatusReserva.COLETADA));
            case "RESERVADO" -> (root, query, cb) -> cb.and(
                    cb.not(cb.exists(reservas(root, query, cb, StatusReserva.COLETADA))),
                    cb.exists(reservas(root, query, cb, StatusReserva.RESERVADA)));
            case "DISPONIVEL" -> (root, query, cb) -> cb.and(
                    cb.not(cb.exists(reservas(root, query, cb, StatusReserva.COLETADA))),
                    cb.not(cb.exists(reservas(root, query, cb, StatusReserva.RESERVADA))));
            default -> throw new IllegalStateException("Situação desconhecida: " + situacao);
        };
    }

    public static Specification<Residuo> priorizandoRegiao(String regiao) {
        String valor = TextoBusca.normalizar(regiao);
        return (root, query, cb) -> {
            if (!Long.class.equals(query.getResultType()) && !long.class.equals(query.getResultType())) {
                query.orderBy(
                        cb.asc(cb.selectCase()
                                .when(cb.equal(TextoBusca.semAcento(cb, root.get("regiao")), valor), 0)
                                .otherwise(1)),
                        cb.desc(cb.coalesce(root.get("dataCadastro"), java.time.LocalDateTime.of(1970, 1, 1, 0, 0))),
                        cb.desc(root.get("id")));
            }
            return cb.conjunction();
        };
    }

    private static Subquery<Long> reservas(Root<Residuo> residuo, CriteriaQuery<?> query,
            CriteriaBuilder cb, StatusReserva status) {
        Subquery<Long> sub = query.subquery(Long.class);
        Root<Reserva> reserva = sub.from(Reserva.class);
        sub.select(reserva.get("id")).where(
                cb.equal(reserva.get("residuo"), residuo),
                cb.equal(reserva.get("status"), status));
        return sub;
    }

}
