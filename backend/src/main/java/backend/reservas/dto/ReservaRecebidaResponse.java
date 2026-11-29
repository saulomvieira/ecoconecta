package backend.reservas.dto;

import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;

import java.time.LocalDateTime;

public record ReservaRecebidaResponse(
        Long id,
        StatusReserva status,
        LocalDateTime dataReserva,
        LocalDateTime dataExpiracao,
        LocalDateTime dataColeta,
        Long residuoId,
        String reservadoPor,
        String telefone
) {
    public static ReservaRecebidaResponse de(Reserva reserva) {
        return new ReservaRecebidaResponse(
                reserva.getId(),
                reserva.getStatus(),
                reserva.getDataReserva(),
                reserva.getDataExpiracao(),
                reserva.getDataColeta(),
                reserva.getResiduo().getId(),
                reserva.getUsuario().getNome(),
                reserva.getUsuario().getTelefone()
        );
    }
}
