package backend.auth.service;
import backend.auth.model.RecuperacaoSenha;
import backend.auth.repository.RecuperacaoSenhaRepository;
import backend.usuarios.repository.UsuarioRepository;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
@Service
public class RecuperacaoSenhaService {
    private final UsuarioRepository usuarios;
    private final RecuperacaoSenhaRepository tokens;
    private final EnvioEmailService email;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    public RecuperacaoSenhaService(UsuarioRepository usuarios, RecuperacaoSenhaRepository tokens,
            EnvioEmailService email) {
        this.usuarios=usuarios; this.tokens=tokens; this.email=email;
    }
    @Transactional
    public void solicitar(String endereco) {
        if (!email.disponivel()) {
            throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE,"Envio de e-mail não configurado");
        }
        if (endereco==null || endereco.isBlank()) return;
        var usuario=usuarios.findByEmail(endereco.trim()).orElse(null);
        if (usuario==null || !Boolean.TRUE.equals(usuario.getAtivo())) return;
        String token=TokenSeguro.novo();
        var recuperacao=new RecuperacaoSenha();
        recuperacao.setUsuario(usuario); recuperacao.setTokenHash(TokenSeguro.hash(token));
        recuperacao.setExpiraEm(LocalDateTime.now().plusMinutes(30));
        tokens.save(recuperacao);
        email.enviar(usuario.getEmail(), "EcoConecta - Recuperação de senha",
                "Para redefinir sua senha, acesse: " + email.linkDoSite("/redefinir-senha?token=" + token)
                + "\nO link expira em 30 minutos.");
    }
    @Transactional
    public void redefinir(String token,String novaSenha) {
        if (token==null || token.isBlank() || novaSenha==null || novaSenha.length()<8)
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Token ou senha inválidos (mínimo 8 caracteres)");
        var registro=tokens.findByTokenHashAndUtilizadoFalse(TokenSeguro.hash(token)).orElseThrow(() ->
            new ResponseStatusException(HttpStatus.BAD_REQUEST,"Token inválido ou utilizado"));
        if (!LocalDateTime.now().isBefore(registro.getExpiraEm()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Token expirado");
        var usuario=registro.getUsuario();
        if (!Boolean.TRUE.equals(usuario.getAtivo()))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Token inválido");
        usuario.setSenha(encoder.encode(novaSenha));
        usuarios.save(usuario);
        registro.setUtilizado(true); tokens.save(registro);
    }
}
