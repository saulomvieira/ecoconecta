package backend.usuarios.service;

import backend.assinaturas.model.StatusAssinatura;
import backend.assinaturas.repository.AssinaturaRepository;
import backend.auth.repository.ConfirmacaoEmailRepository;
import backend.auth.repository.RecuperacaoSenhaRepository;
import backend.reservas.model.Reserva.StatusReserva;
import backend.reservas.repository.ReservaRepository;
import backend.residuos.model.Residuo;
import backend.residuos.repository.ResiduoRepository;
import backend.usuarios.model.Perfil;
import backend.usuarios.model.Usuario;
import backend.usuarios.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
public class ExclusaoContaService {

    static final String NOME_ANONIMO = "Usuário removido";

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private final UsuarioRepository usuarios;
    private final ResiduoRepository residuos;
    private final ReservaRepository reservas;
    private final AssinaturaRepository assinaturas;
    private final RecuperacaoSenhaRepository recuperacoes;
    private final ConfirmacaoEmailRepository confirmacoes;

    public ExclusaoContaService(
            UsuarioRepository usuarios,
            ResiduoRepository residuos,
            ReservaRepository reservas,
            AssinaturaRepository assinaturas,
            RecuperacaoSenhaRepository recuperacoes, ConfirmacaoEmailRepository confirmacoes) {
        this.usuarios = usuarios;
        this.residuos = residuos;
        this.reservas = reservas;
        this.assinaturas = assinaturas;
        this.recuperacoes = recuperacoes;
        this.confirmacoes = confirmacoes;
    }

    @Transactional
    public void excluirPropriaConta(String senha) {

        Long id = usuarioAutenticadoId();

        Usuario usuario = usuarios.findById(id)
                .filter(u -> Boolean.TRUE.equals(u.getAtivo()))
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Usuário não encontrado"
                ));

        if (usuario.getPerfil() == Perfil.ADMIN) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Administradores não podem excluir a própria conta; "
                            + "peça a outro administrador para desativá-la"
            );
        }

        if (senha == null || !passwordEncoder.matches(senha, usuario.getSenha())) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Senha incorreta"
            );
        }

        reservas.cancelarAtivasDoUsuario(
                id, StatusReserva.RESERVADA, StatusReserva.CANCELADA);

        for (Residuo residuo : residuos.findByUsuarioId(id)) {
            if (!reservas.existsByResiduoId(residuo.getId())) {
                residuos.delete(residuo);
            }
        }

        assinaturas.findByUsuarioIdAndStatus(id, StatusAssinatura.ATIVA)
                .ifPresent(assinatura -> {
                    assinatura.setStatus(StatusAssinatura.CANCELADA);
                    assinaturas.save(assinatura);
                });

        recuperacoes.excluirDoUsuario(id);
        confirmacoes.excluirDoUsuario(id);

        anonimizar(usuario);
        usuarios.save(usuario);
    }

    static void anonimizar(Usuario usuario) {
        usuario.setNome(NOME_ANONIMO);
        usuario.setEmail("removido-" + usuario.getId() + "@ecoconecta.invalid");
        usuario.setTelefone(null);
        usuario.setRegiao(null);
        usuario.setSenha(new BCryptPasswordEncoder().encode(UUID.randomUUID().toString()));
        usuario.setAtivo(false);
    }

    private Long usuarioAutenticadoId() {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autenticação necessária"
            );
        }

        return Long.valueOf(jwt.getSubject());
    }
}
