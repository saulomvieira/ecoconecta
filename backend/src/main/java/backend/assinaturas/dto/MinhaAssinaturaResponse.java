package backend.assinaturas.dto;

import java.time.LocalDate;

public record MinhaAssinaturaResponse(
        Long id,
        Long planoId,
        String planoNome,
        String status,
        LocalDate dataInicio,
        LocalDate dataFim
) {}
