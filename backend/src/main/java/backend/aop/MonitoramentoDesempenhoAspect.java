package backend.aop;

import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Aspect
@Component
public class MonitoramentoDesempenhoAspect {

    private static final Logger log =
            LoggerFactory.getLogger(MonitoramentoDesempenhoAspect.class);

    private final long limiteMs;

    public MonitoramentoDesempenhoAspect(
            @Value("${app.monitoramento.limite-ms:2000}") long limiteMs) {
        this.limiteMs = limiteMs;
    }

    @Around("within(@org.springframework.web.bind.annotation.RestController *)")
    public Object medir(ProceedingJoinPoint joinPoint) throws Throwable {
        long inicio = System.nanoTime();
        try {
            return joinPoint.proceed();
        } finally {
            long duracaoMs = (System.nanoTime() - inicio) / 1_000_000;
            String operacao = joinPoint.getSignature().toShortString();

            if (duracaoMs > limiteMs) {
                log.warn("Requisição lenta: {} levou {} ms (limite {} ms)",
                        operacao, duracaoMs, limiteMs);
            } else if (log.isDebugEnabled()) {
                log.debug("{} levou {} ms", operacao, duracaoMs);
            }
        }
    }
}
