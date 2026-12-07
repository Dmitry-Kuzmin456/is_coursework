package ru.remkomstroy.integration.impl;

import static ru.remkomstroy.service.support.WorkflowException.Kind.UNAVAILABLE;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;

import ru.remkomstroy.integration.interfaces.ResetLinkSender;
import ru.remkomstroy.service.support.WorkflowException;

import java.util.Properties;

@ApplicationScoped
public class ResetLinkSenderImpl implements ResetLinkSender {
    @Override
    public void requireConfigured() {
        if (System.getenv("REMKOMSTROY_SMTP_HOST") == null
                || System.getenv("REMKOMSTROY_SMTP_FROM") == null) {
            throw new WorkflowException(
                    UNAVAILABLE, "Отправка писем восстановления пока недоступна");
        }
    }

    @Override
    public void sendResetLink(String email, String token) {
        requireConfigured();
        try {
            var settings = new Properties();
            settings.setProperty("mail.smtp.host", System.getenv("REMKOMSTROY_SMTP_HOST"));
            settings.setProperty(
                    "mail.smtp.port", System.getenv().getOrDefault("REMKOMSTROY_SMTP_PORT", "587"));
            settings.setProperty("mail.smtp.starttls.enable", "true");
            settings.setProperty(
                    "mail.smtp.starttls.required",
                    System.getenv().getOrDefault("REMKOMSTROY_SMTP_REQUIRE_TLS", "true"));
            settings.setProperty("mail.smtp.connectiontimeout", "5000");
            settings.setProperty("mail.smtp.timeout", "5000");
            settings.setProperty("mail.smtp.writetimeout", "5000");
            String user = System.getenv("REMKOMSTROY_SMTP_USER");
            settings.setProperty("mail.smtp.auth", Boolean.toString(user != null));
            MimeMessage message = new MimeMessage(Session.getInstance(settings));
            message.setFrom(new InternetAddress(System.getenv("REMKOMSTROY_SMTP_FROM")));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(email));
            message.setSubject("РемКомСтрой — восстановление доступа", "UTF-8");
            String resetUrl = System.getenv("REMKOMSTROY_RESET_URL");
            String reset =
                    resetUrl == null
                            ? "Код восстановления: " + token
                            : resetUrl + (resetUrl.contains("?") ? "&" : "?") + "token=" + token;
            message.setText(reset + "\nСрок действия — 20 минут.", "UTF-8");
            if (user == null) {
                Transport.send(message);
            } else {
                Transport.send(message, user, System.getenv("REMKOMSTROY_SMTP_PASSWORD"));
            }
        } catch (MessagingException ex) {
            throw new WorkflowException(UNAVAILABLE, "Не удалось отправить письмо восстановления");
        }
    }
}
