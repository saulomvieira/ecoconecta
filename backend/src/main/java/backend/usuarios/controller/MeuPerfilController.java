package backend.usuarios.controller;
import backend.usuarios.dto.MeuPerfilResponse;
import backend.usuarios.service.ExclusaoContaService;
import backend.usuarios.service.MeuPerfilService;
import backend.usuarios.service.UsuarioService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
@RestController
@RequestMapping("/usuarios/me")
public class MeuPerfilController {
    private final MeuPerfilService service;
    private final UsuarioService usuarioService;
    private final ExclusaoContaService exclusaoContaService;
    public MeuPerfilController(MeuPerfilService service, UsuarioService usuarioService,
            ExclusaoContaService exclusaoContaService) {
        this.service=service;
        this.usuarioService=usuarioService;
        this.exclusaoContaService=exclusaoContaService;
    }
    @GetMapping
    public MeuPerfilResponse consultar() {return service.consultar();}

    @PutMapping
    public MeuPerfilResponse atualizar(@Valid @RequestBody AtualizarPerfilRequest request) {
        usuarioService.atualizarPerfil(request.nome().trim(), request.email().trim(),
                request.regiao(), request.telefone());
        return service.consultar();
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void excluir(@Valid @RequestBody ExcluirContaRequest request) {
        exclusaoContaService.excluirPropriaConta(request.senha());
    }

    public record ExcluirContaRequest(
            @NotBlank(message = "Informe sua senha para confirmar") String senha
    ) {}

    public record AtualizarPerfilRequest(
            @NotBlank(message = "O nome é obrigatório") String nome,
            @NotBlank(message = "O e-mail é obrigatório") @Email(message = "O e-mail deve ser válido") String email,
            String regiao,
            @NotBlank(message = "O telefone é obrigatório") String telefone
    ) {}
}
