package backend.comum;

import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;

import java.text.Normalizer;
import java.util.Locale;

public final class TextoBusca {

    private static final String COM_ACENTO = "áàâãäéèêëíìîïóòôõöúùûüç";
    private static final String SEM_ACENTO = "aaaaaeeeeiiiiooooouuuuc";

    private TextoBusca() {}

    public static String normalizar(String texto) {
        if (texto == null) return "";
        return Normalizer.normalize(texto.trim(), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT);
    }

    public static Expression<String> semAcento(CriteriaBuilder cb, Expression<String> coluna) {
        return cb.function("translate", String.class, cb.lower(coluna),
                cb.literal(COM_ACENTO), cb.literal(SEM_ACENTO));
    }

    public static String contem(String termoNormalizado) {
        String escapado = termoNormalizado.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escapado + "%";
    }
}
