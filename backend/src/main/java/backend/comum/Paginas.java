package backend.comum;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;

public final class Paginas {

    private Paginas() {}

    public static Pageable ordenado(Pageable pageable, Sort ordem) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(), ordem);
    }

    public static Pageable semOrdem(Pageable pageable) {
        return PageRequest.of(pageable.getPageNumber(), pageable.getPageSize());
    }
}
