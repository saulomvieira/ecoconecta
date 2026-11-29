package backend.aop;

import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.core.annotation.AnnotationUtils;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Aspect
@Component
public class AutorizacaoAspect {

    @Before("@annotation(backend.aop.SomenteAdmin) || @within(backend.aop.SomenteAdmin)")
    public void exigirAdmin(JoinPoint joinPoint) {
        Authentication authentication =
                SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null
                || !(authentication.getPrincipal() instanceof Jwt jwt)) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Autenticação necessária"
            );
        }

        if (!"ADMIN".equals(jwt.getClaimAsString("perfil"))) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    anotacao(joinPoint).value()
            );
        }
    }

    private SomenteAdmin anotacao(JoinPoint joinPoint) {
        MethodSignature assinatura = (MethodSignature) joinPoint.getSignature();
        SomenteAdmin noMetodo = AnnotationUtils.findAnnotation(
                assinatura.getMethod(), SomenteAdmin.class);
        if (noMetodo != null) {
            return noMetodo;
        }
        return AnnotationUtils.findAnnotation(
                joinPoint.getTarget().getClass(), SomenteAdmin.class);
    }
}
