package backend.aop;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.aop.aspectj.annotation.AspectJProxyFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AutorizacaoAspectTest {

    static class Operacoes {
        @SomenteAdmin
        public String restrita() {
            return "ok";
        }

        @SomenteAdmin("Mensagem própria")
        public String comMensagem() {
            return "ok";
        }

        public String livre() {
            return "ok";
        }
    }

    @SomenteAdmin
    static class TodaRestrita {
        public String qualquer() {
            return "ok";
        }
    }

    private Operacoes operacoes;
    private TodaRestrita todaRestrita;

    @BeforeEach
    void preparar() {
        operacoes = comAspecto(new Operacoes());
        todaRestrita = comAspecto(new TodaRestrita());
    }

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void administradorExecutaMetodoRestrito() {
        autenticarComo("ADMIN");

        assertThat(operacoes.restrita()).isEqualTo("ok");
        assertThat(todaRestrita.qualquer()).isEqualTo("ok");
    }

    @Test
    void usuarioComumRecebe403ComAMensagemDaAnotacao() {
        autenticarComo("USUARIO");

        assertThatThrownBy(operacoes::restrita)
                .isInstanceOfSatisfying(ResponseStatusException.class, e -> {
                    assertThat(e.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(e.getReason()).isEqualTo("Acesso permitido apenas para administradores");
                });
        assertThatThrownBy(operacoes::comMensagem)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getReason()).isEqualTo("Mensagem própria"));
        assertThatThrownBy(todaRestrita::qualquer)
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void semAutenticacaoRecebe401() {
        assertThatThrownBy(operacoes::restrita)
                .isInstanceOfSatisfying(ResponseStatusException.class,
                        e -> assertThat(e.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED));
    }

    @Test
    void metodoSemAnotacaoNaoEhVerificado() {
        autenticarComo("USUARIO");

        assertThat(operacoes.livre()).isEqualTo("ok");
    }

    private static <T> T comAspecto(T alvo) {
        AspectJProxyFactory fabrica = new AspectJProxyFactory(alvo);
        fabrica.setProxyTargetClass(true);
        fabrica.addAspect(new AutorizacaoAspect());
        return fabrica.getProxy();
    }

    private static void autenticarComo(String perfil) {
        Jwt jwt = Jwt.withTokenValue("token")
                .header("alg", "none")
                .subject("1")
                .claim("perfil", perfil)
                .build();
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
    }
}
