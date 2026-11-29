package backend.auth.controller;
import backend.auth.service.ConfirmacaoEmailService;
import backend.auth.service.RecuperacaoSenhaService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.Map;
@RestController
@RequestMapping("/auth")
public class RecuperacaoSenhaController {
    private final RecuperacaoSenhaService service;
    private final ConfirmacaoEmailService confirmacao;
    public RecuperacaoSenhaController(RecuperacaoSenhaService service, ConfirmacaoEmailService confirmacao) {
        this.service=service; this.confirmacao=confirmacao;
    }
    @PostMapping("/confirmar-email")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmarEmail(@Valid @RequestBody ConfirmarEmailRequest req) {
        confirmacao.confirmar(req.token());
    }
    @PostMapping("/reenviar-confirmacao")
    public Map<String,String> reenviarConfirmacao(@Valid @RequestBody SolicitarRequest req) {
        confirmacao.reenviar(req.email());
        return Map.of("mensagem","Se a conta existir e ainda não estiver confirmada, enviaremos um novo link.");
    }
    public record ConfirmarEmailRequest(@NotBlank String token) {}
    @PostMapping("/esqueci-senha")
    public Map<String,String> solicitar(@Valid @RequestBody SolicitarRequest req) {
        service.solicitar(req.email());
        return Map.of("mensagem","Se a conta existir, enviaremos as instruções de recuperação.");
    }
    @PostMapping("/redefinir-senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void redefinir(@Valid @RequestBody RedefinirRequest req) {
        service.redefinir(req.token(),req.novaSenha());
    }
    public record SolicitarRequest(@NotBlank @Email String email) {}
    public record RedefinirRequest(@NotBlank String token,@NotBlank String novaSenha) {}
}
