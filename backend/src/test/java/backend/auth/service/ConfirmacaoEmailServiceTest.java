package backend.auth.service;

import backend.auth.model.ConfirmacaoEmail;
import backend.auth.repository.ConfirmacaoEmailRepository;
import backend.usuarios.model.Usuario;
import backend.usuarios.repository.UsuarioRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailSendException;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfirmacaoEmailServiceTest {

    private ConfirmacaoEmailRepository confirmacoes;
    private UsuarioRepository usuarios;
    private EnvioEmailService email;
    private ConfirmacaoEmailService service;
    private Usuario usuario;

    @BeforeEach
    void preparar() {
        confirmacoes = mock(ConfirmacaoEmailRepository.class);
        usuarios = mock(UsuarioRepository.class);
        email = mock(EnvioEmailService.class);
        when(email.disponivel()).thenReturn(true);
        when(email.linkDoSite(anyString())).thenAnswer(i -> "http://site" + i.getArgument(0));
        service = new ConfirmacaoEmailService(confirmacoes, usuarios, email, true);

        usuario = new Usuario();
        usuario.setId(3L);
        usuario.setNome("Ana");
        usuario.setEmail("ana@exemplo.com");
        usuario.setAtivo(true);
        usuario.setEmailConfirmado(false);
        when(usuarios.findByEmail("ana@exemplo.com")).thenReturn(Optional.of(usuario));
    }

    @Test
    void semSmtpAConfirmacaoNaoEhExigida() {
        when(email.disponivel()).thenReturn(false);
        assertThat(new ConfirmacaoEmailService(confirmacoes, usuarios, email, true).exigida()).isFalse();
        assertThat(new ConfirmacaoEmailService(confirmacoes, usuarios, email, false).exigida()).isFalse();
    }

    @Test
    void enviaOLinkEGuardaSoOHashDoToken() {
        service.enviar(usuario);

        ArgumentCaptor<String> texto = ArgumentCaptor.forClass(String.class);
        verify(email).enviar(eq("ana@exemplo.com"), anyString(), texto.capture());
        Matcher link = Pattern.compile("/confirmar-email\\?token=([\\w-]+)").matcher(texto.getValue());
        assertThat(link.find()).isTrue();

        ArgumentCaptor<ConfirmacaoEmail> salvo = ArgumentCaptor.forClass(ConfirmacaoEmail.class);
        verify(confirmacoes).save(salvo.capture());
        assertThat(salvo.getValue().getTokenHash())
                .isEqualTo(TokenSeguro.hash(link.group(1)))
                .isNotEqualTo(link.group(1));
        assertThat(salvo.getValue().getExpiraEm()).isAfter(LocalDateTime.now().plusHours(23));
    }

    @Test
    void falhaNoEnvioViraErro503ParaDesfazerOCadastro() {
        doThrow(new MailSendException("smtp fora")).when(email).enviar(anyString(), anyString(), anyString());

        assertThatThrownBy(() -> service.enviar(usuario))
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.SERVICE_UNAVAILABLE));
    }

    @Test
    void linkValidoConfirmaAContaEDeixaDeValer() {
        ConfirmacaoEmail registro = registro(LocalDateTime.now().plusHours(1));
        when(confirmacoes.findByTokenHashAndUtilizadoFalse(TokenSeguro.hash("tok"))).thenReturn(Optional.of(registro));

        service.confirmar("tok");

        assertThat(usuario.getEmailConfirmado()).isTrue();
        assertThat(registro.isUtilizado()).isTrue();
        verify(usuarios).save(usuario);
    }

    @Test
    void linkExpiradoOuDesconhecidoNaoConfirma() {
        when(confirmacoes.findByTokenHashAndUtilizadoFalse(TokenSeguro.hash("velho")))
                .thenReturn(Optional.of(registro(LocalDateTime.now().minusMinutes(1))));
        when(confirmacoes.findByTokenHashAndUtilizadoFalse(TokenSeguro.hash("qualquer"))).thenReturn(Optional.empty());

        for (String token : new String[]{"velho", "qualquer", ""}) {
            assertThatThrownBy(() -> service.confirmar(token))
                    .isInstanceOfSatisfying(ResponseStatusException.class,
                            e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST));
        }
        assertThat(usuario.getEmailConfirmado()).isFalse();
    }

    @Test
    void reenvioRespeitaOIntervaloDeUmMinuto() {
        ConfirmacaoEmail recente = registro(LocalDateTime.now().plusHours(24));
        recente.setCriadoEm(LocalDateTime.now().minusSeconds(20));
        when(confirmacoes.findFirstByUsuarioIdOrderByCriadoEmDesc(3L)).thenReturn(Optional.of(recente));

        service.reenviar("ana@exemplo.com");
        verify(email, never()).enviar(anyString(), anyString(), anyString());

        recente.setCriadoEm(LocalDateTime.now().minusMinutes(2));
        service.reenviar("ana@exemplo.com");
        verify(email).enviar(eq("ana@exemplo.com"), anyString(), anyString());
    }

    @Test
    void reenvioNaoFazNadaParaContaInexistenteOuJaConfirmada() {
        service.reenviar("ninguem@exemplo.com");
        usuario.setEmailConfirmado(true);
        service.reenviar("ana@exemplo.com");

        verify(email, never()).enviar(anyString(), anyString(), anyString());
        verify(confirmacoes, never()).save(any());
    }

    private ConfirmacaoEmail registro(LocalDateTime expiraEm) {
        ConfirmacaoEmail c = new ConfirmacaoEmail();
        c.setUsuario(usuario);
        c.setCriadoEm(LocalDateTime.now().minusHours(1));
        c.setExpiraEm(expiraEm);
        return c;
    }
}
