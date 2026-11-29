package backend.reservas.controller;

import backend.comum.PaginaResponse;
import org.springframework.data.domain.Pageable;
import java.util.Map;

import backend.reservas.dto.ReservaRecebidaResponse;
import backend.reservas.model.Reserva;
import backend.reservas.model.Reserva.StatusReserva;
import backend.reservas.service.ReservaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequestMapping("/reservas")
public class ReservaController {

    private final ReservaService reservaService;

    public ReservaController(ReservaService reservaService) {
        this.reservaService = reservaService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Reserva cadastrar(
            @Valid @RequestBody NovaReservaRequest request) {

        return reservaService.cadastrar(
                request.usuarioId(),
                request.residuoId()
        );
    }

    @GetMapping
    public List<Reserva> listar() {
        return reservaService.listar();
    }

    @GetMapping("/recebidas")
    public List<ReservaRecebidaResponse> listarRecebidas(
            @RequestParam(required = false) List<Long> residuoIds) {
        return reservaService.listarRecebidas(residuoIds);
    }

    @GetMapping("/{id}")
    public Reserva buscarPorId(@PathVariable Long id) {
        return reservaService.buscarPorId(id);
    }

    @PutMapping("/{id}")
    public Reserva atualizar(
            @PathVariable Long id,
            @Valid @RequestBody AtualizarReservaRequest request) {

        return reservaService.atualizar(
                id,
                request.status()
        );
    }

    @PatchMapping("/{id}/estender")
    public ReservaRecebidaResponse estender(@PathVariable Long id) {
        return reservaService.estender(id);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@PathVariable Long id) {
        reservaService.excluir(id);
    }

    public record NovaReservaRequest(

            @NotNull(message = "O usuário é obrigatório")
            Long usuarioId,

            @NotNull(message = "O resíduo é obrigatório")
            Long residuoId

    ) {}

    public record AtualizarReservaRequest(

            @NotNull(message = "O status é obrigatório")
            StatusReserva status

    ) {}

    @GetMapping("/minhas")
    public PaginaResponse<Reserva> listarMinhasReservas(
            @RequestParam(required = false) StatusReserva status,
            Pageable pageable) {
        return reservaService.listarMinhasReservas(status, pageable);
    }

    @GetMapping("/minhas/resumo")
    public Map<String, Long> resumoMinhasReservas() {
        return reservaService.resumoMinhasReservas();
    }
}
