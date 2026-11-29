package backend.usuarios.service;

import backend.assinaturas.model.Assinatura;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class ExclusaoContaServiceTest {

    private static final long USUARIO_ID = 7L;
    private static final String SENHA = "senhaCorreta123";

    private UsuarioRepository usuarios;
    private ResiduoRepository residuos;
    private ReservaRepository reservas;
    private AssinaturaRepository assinaturas;
    private RecuperacaoSenhaRepository recuperacoes;
    private ConfirmacaoEmailRepository confirmacoes;
    private ExclusaoContaService service;

    private Usuario usuario;

    @BeforeEach
    void preparar() {
        usuarios = mock(UsuarioRepository.class);
        residuos = mock(ResiduoRepository.class);
        reservas = mock(ReservaRepository.class);
        assinaturas = mock(AssinaturaRepository.class);
        recuperacoes = mock(RecuperacaoSenhaRepository.class);
        confirmacoes = mock(ConfirmacaoEmailRepository.class);
        service = new ExclusaoContaService(usuarios, residuos, reservas, assinaturas, recuperacoes, confirmacoes);

        usuario = new Usuario();
        usuario.setId(USUARIO_ID);
        usuario.setNome("Ana Souza");
        usuario.setEmail("ana@exemplo.com");
        usuario.setTelefone("85999990000");
        usuario.setRegiao("Aldeota");
        usuario.setSenha(new BCryptPasswordEncoder().encode(SENHA));
        usuario.setPerfil(Perfil.USUARIO);
        usuario.setAtivo(true);
        when(usuarios.findById(USUARIO_ID)).thenReturn(Optional.of(usuario));
        when(residuos.findByUsuarioId(USUARIO_ID)).thenReturn(List.of());
        when(assinaturas.findByUsuarioIdAndStatus(USUARIO_ID, StatusAssinatura.ATIVA))
                .thenReturn(Optional.empty());

        autenticarComo(USUARIO_ID);
    }

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void anonimizaOsDadosPessoaisEDesativaAConta() {
        String hashAnterior = usuario.getSenha();

        service.excluirPropriaConta(SENHA);

        assertThat(usuario.getNome()).isEqualTo(ExclusaoContaService.NOME_ANONIMO);
        assertThat(usuario.getEmail()).isEqualTo("removido-7@ecoconecta.invalid");
        assertThat(usuario.getTelefone()).isNull();
        assertThat(usuario.getRegiao()).isNull();
        assertThat(usuario.getSenha()).isNotEqualTo(hashAnterior);
        assertThat(usuario.getAtivo()).isFalse();
        verify(usuarios).save(usuario);
        verify(recuperacoes).excluirDoUsuario(USUARIO_ID);
        verify(confirmacoes).excluirDoUsuario(USUARIO_ID);
    }

    @Test
    void cancelaAsReservasAtivasFeitasERecebidas() {
        service.excluirPropriaConta(SENHA);

        verify(reservas).cancelarAtivasDoUsuario(
                USUARIO_ID, StatusReserva.RESERVADA, StatusReserva.CANCELADA);
    }

    @Test
    void apagaSoOsResiduosSemHistoricoDeReservas() {
        Residuo semHistorico = residuo(1L);
        Residuo comHistorico = residuo(2L);
        when(residuos.findByUsuarioId(USUARIO_ID)).thenReturn(List.of(semHistorico, comHistorico));
        when(reservas.existsByResiduoId(1L)).thenReturn(false);
        when(reservas.existsByResiduoId(2L)).thenReturn(true);

        service.excluirPropriaConta(SENHA);

        verify(residuos).delete(semHistorico);
        verify(residuos, never()).delete(comHistorico);
    }

    @Test
    void cancelaAAssinaturaAtiva() {
        Assinatura assinatura = new Assinatura();
        assinatura.setStatus(StatusAssinatura.ATIVA);
        when(assinaturas.findByUsuarioIdAndStatus(USUARIO_ID, StatusAssinatura.ATIVA))
                .thenReturn(Optional.of(assinatura));

        service.excluirPropriaConta(SENHA);

        assertThat(assinatura.getStatus()).isEqualTo(StatusAssinatura.CANCELADA);
        verify(assinaturas).save(assinatura);
    }

    @Test
    void senhaIncorretaNaoAlteraNada() {
        assertThatThrownBy(() -> service.excluirPropriaConta("errada"))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));

        assertThat(usuario.getAtivo()).isTrue();
        assertThat(usuario.getEmail()).isEqualTo("ana@exemplo.com");
        verifyNoInteractions(reservas, residuos, assinaturas, recuperacoes, confirmacoes);
        verify(usuarios, never()).save(any());
    }

    @Test
    void administradorNaoExcluiAPropriaConta() {
        usuario.setPerfil(Perfil.ADMIN);

        assertThatThrownBy(() -> service.excluirPropriaConta(SENHA))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.CONFLICT));

        assertThat(usuario.getAtivo()).isTrue();
        verify(usuarios, never()).save(any());
    }

    private Residuo residuo(long id) {
        Residuo residuo = new Residuo();
        residuo.setId(id);
        residuo.setUsuario(usuario);
        return residuo;
    }

    private void autenticarComo(long usuarioId) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject(String.valueOf(usuarioId))
                .claim("perfil", "USUARIO")
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
