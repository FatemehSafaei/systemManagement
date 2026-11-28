package org.example.systemmanagement.service;

import org.example.systemmanagement.config.AppMailProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class MailService {

    private static final Logger log = LoggerFactory.getLogger(MailService.class);

    private final ObjectProvider<JavaMailSender> mailSender;
    private final AppMailProperties properties;

    public MailService(ObjectProvider<JavaMailSender> mailSender, AppMailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    public boolean isEnabled() {
        return properties.isEnabled() && mailSender.getIfAvailable() != null;
    }

    /**
     * @return true if the email was handed to SMTP successfully
     */
    public boolean sendText(String to, String subject, String body) {
        if (!properties.isEnabled()) {
            log.info("Mail disabled — skip send to {} subject={}", to, subject);
            return false;
        }
        JavaMailSender sender = mailSender.getIfAvailable();
        if (sender == null) {
            log.warn("Mail enabled but JavaMailSender is not available");
            return false;
        }
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(properties.getFrom());
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            sender.send(message);
            return true;
        } catch (Exception ex) {
            log.error("Failed to send mail to {}: {}", to, ex.toString());
            return false;
        }
    }

    public String buildResetLink(String token) {
        String base = properties.getPublicBaseUrl();
        if (base == null || base.isBlank()) {
            base = "http://localhost:8080";
        }
        if (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/?resetToken=" + token;
    }

    public boolean exposeResetLinkWhenMailFails() {
        return properties.isExposeResetLinkWhenMailFails();
    }
}
