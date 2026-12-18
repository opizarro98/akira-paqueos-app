package com.akira.parqueos.auth.service;

import com.akira.parqueos.config.AppProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

@Slf4j
@Service
@RequiredArgsConstructor
public class CorreoService {

    private final JavaMailSender mailSender;
    private final AppProperties props;

    @Async
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void enviarRecuperacion(RecuperacionPasswordService.CorreoRecuperacionSolicitado evento) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setFrom(props.mailFrom());
        msg.setTo(evento.email());
        msg.setSubject("Recuperación de contraseña - Akira Parqueos");
        msg.setText("""
                Hola %s,

                Recibimos una solicitud para restablecer su contraseña.
                Ingrese al siguiente enlace (válido por %d minutos):

                %s

                Si usted no realizó esta solicitud, ignore este mensaje.
                """.formatted(evento.nombre(), evento.minutos(), evento.enlace()));
        try {
            mailSender.send(msg);
        } catch (MailException e) {
            log.error("No se pudo enviar el correo de recuperación: {}", e.getMessage());
        }
    }
}
