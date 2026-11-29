package backend.auth.service;

import backend.auth.model.ConfirmacaoEmail;
import backend.auth.repository.ConfirmacaoEmailRepository;
import backend.usuarios.model.Usuario;
import backend.usuarios.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.LocalDateTime;

@Service
public class ConfirmacaoEmailService {

    private static final Logger log = LoggerFactory.getLogger(ConfirmacaoEmailService.class);
    static final Duration VALIDADE = Duration.ofHours(24);
    static final Duration INTERVALO_REENVIO = Duration.ofMinutes(1);

    private final ConfirmacaoEmailRepository confirmacoes;
    private final UsuarioRepository usuarios;
    private final EnvioEmailService email;
    private final boolean habilitada;

    public ConfirmacaoEmailService(ConfirmacaoEmailRepository confirmacoes, UsuarioRepository usuarios,
            EnvioEmailService email,
            @Value("${app.cadastro.confirmar-email:true}") boolean habilitada) {
        this.confirmacoes = confirmacoes;
        this.usuarios = usuarios;
        this.email = email;
        this.habilitada = habilitada;
        if (habilitada && !email.disponivel()) {
            log.warn("SMTP não configurado: novos cadastros entram sem confirmar o e-mail");
        }
    }

    public boolean exigida() {
        return habilitada && email.disponivel();
    }

    @Transactional
    public void enviar(Usuario usuario) {
        String token = TokenSeguro.novo();
        ConfirmacaoEmail confirmacao = new ConfirmacaoEmail();
        confirmacao.setUsuario(usuario);
        confirmacao.setTokenHash(TokenSeguro.hash(token));
        confirmacao.setCriadoEm(LocalDateTime.now());
        confirmacao.setExpiraEm(LocalDateTime.now().plus(VALIDADE));
        confirmacoes.save(confirmacao);
        try {
            email.enviar(usuario.getEmail(), "EcoConecta - Confirme seu e-mail",
                    "Olá, " + usuario.getNome() + "!\n\n"
                    + "Para ativar sua conta no EcoConecta, confirme seu e-mail acessando:\n"
                    + email.linkDoSite("/confirmar-email?token=" + token) + "\n\n"
                    + "O link vale por 24 horas. Se você não criou esta conta, ignore este e-mail.");
        } catch (MailException e) {
            log.error("Falha ao enviar o e-mail de confirmação para o usuário {}", usuario.getId(), e);
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,
                    "Não foi possível enviar o e-mail de confirmação. Tente novamente em instantes.");
        }
    }

    @Transactional
    public void confirmar(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link de confirmação inválido");
        }
        ConfirmacaoEmail registro = confirmacoes.findByTokenHashAndUtilizadoFalse(TokenSeguro.hash(token))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Link de confirmação inválido ou já utilizado"));
        if (!LocalDateTime.now().isBefore(registro.getExpiraEm())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Este link expirou. Peça um novo na tela de login.");
        }
        Usuario usuario = registro.getUsuario();
        if (!Boolean.TRUE.equals(usuario.getAtivo())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Link de confirmação inválido");
        }
        usuario.setEmailConfirmado(true);
        usuarios.save(usuario);
        registro.setUtilizado(true);
        confirmacoes.save(registro);
    }

    @Transactional
    public void reenviar(String endereco) {
        if (!exigida() || endereco == null || endereco.isBlank()) return;
        Usuario usuario = usuarios.findByEmail(endereco.trim()).orElse(null);
        if (usuario == null || !Boolean.TRUE.equals(usuario.getAtivo())
                || Boolean.TRUE.equals(usuario.getEmailConfirmado())) {
            return;
        }
        boolean enviadoAgora = confirmacoes.findFirstByUsuarioIdOrderByCriadoEmDesc(usuario.getId())
                .map(c -> c.getCriadoEm().isAfter(LocalDateTime.now().minus(INTERVALO_REENVIO)))
                .orElse(false);
        if (!enviadoAgora) {
            enviar(usuario);
        }
    }
}
