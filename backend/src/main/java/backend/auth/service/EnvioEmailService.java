package backend.auth.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class EnvioEmailService {

    private final ObjectProvider<JavaMailSender> mailProvider;
    private final String remetente;
    private final String smtpHost;
    private final String urlFrontend;

    public EnvioEmailService(ObjectProvider<JavaMailSender> mailProvider,
            @Value("${app.mail.from:}") String remetente,
            @Value("${spring.mail.host:}") String smtpHost,
            @Value("${app.frontend.url:http://localhost:3000}") String urlFrontend) {
        this.mailProvider = mailProvider;
        this.remetente = remetente;
        this.smtpHost = smtpHost;
        this.urlFrontend = urlFrontend.replaceAll("/+$", "");
    }

    public boolean disponivel() {
        return mailProvider.getIfAvailable() != null && !remetente.isBlank() && !smtpHost.isBlank();
    }

    public String linkDoSite(String caminho) {
        return urlFrontend + caminho;
    }

    public void enviar(String para, String assunto, String texto) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(remetente);
        msg.setTo(para);
        msg.setSubject(assunto);
        msg.setText(texto);
        mailProvider.getObject().send(msg);
    }
}
