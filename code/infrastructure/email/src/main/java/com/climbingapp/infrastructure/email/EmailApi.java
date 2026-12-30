package com.climbingapp.infrastructure.email;

import com.resend.Resend;
import com.resend.core.exception.ResendException;
import com.resend.services.emails.model.CreateEmailOptions;
import com.resend.services.emails.model.CreateEmailResponse;

import lombok.extern.slf4j.Slf4j;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Slf4j
@Component
public class EmailApi {

    public EmailApi(@Value("${resend.apikey}") String apikey) {
        this.resend = new Resend(apikey);
    }

    private final Resend resend;

    private static final String FROM = "climbd-service@climbd.net";

    public void sendAccountActivation(String to, String link) throws EmailException {
        CreateEmailOptions params =
                CreateEmailOptions.builder()
                        .from(FROM)
                        .to(to)
                        .subject("Climbd activacion de cuenta")
                        .text(
                                """
                        Hola:

                        Para activar tu cuenta de Climbd, abre este enlace:

                        %s

                        El enlace caduca en 24 horas y solo se puede usar una vez.
                        Si no has creado una cuenta, ignora este correo.
                        """
                                        .formatted(link))
                        .build();
        try {
            resend.emails().send(params);
        } catch (ResendException | RuntimeException e) { // Runtime: Resend is unreachable
            log.error("Error enviando correo de activacion de cuenta, {}", e.getMessage());
            throw new EmailException(e.getMessage(), e);
        }
    }

    public String sendPasswordReset(String to, String link) throws EmailException {
        CreateEmailOptions params =
                CreateEmailOptions.builder()
                        .from(FROM)
                        .to(to)
                        .subject("Climbd cambio de contraseña")
                        .text(
                                """
                        Hola:

                        Para cambiar tu contraseña de Climbd, abre este enlace:

                        %s

                        El enlace caduca en 30 minutos y solo se puede usar una vez.
                        Si no has pedido este cambio, ignora este correo.
                        """
                                        .formatted(link))
                        .build();
        try {
            CreateEmailResponse email = resend.emails().send(params);
            return email.getId();
        } catch (ResendException | RuntimeException e) { // Runtime: Resend is unreachable
            log.error("Error enviando correo de cambio de contraseña, {}", e.getMessage());
            throw new EmailException(e.getMessage(), e);
        }
    }
}
