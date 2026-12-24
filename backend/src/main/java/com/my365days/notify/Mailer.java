package com.my365days.notify;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.stereotype.Component;

/** Plain-text email over SMTP. Message bodies are never logged. */
@Component
public class Mailer {
    private static final Logger LOG = LoggerFactory.getLogger(Mailer.class);

    private final JavaMailSenderImpl sender = new JavaMailSenderImpl();
    private final String from;
    private final boolean configured;

    Mailer(@Value("${mail.host}") String host, @Value("${mail.port}") int port, @Value("${mail.username}") String username,
           @Value("${mail.password}") String password, @Value("${mail.from}") String from, @Value("${mail.starttls}") boolean starttls) {
        this.from = from.trim();
        this.configured = !host.isBlank() && !this.from.isEmpty();
        sender.setHost(host.trim());
        sender.setPort(port);
        var p = sender.getJavaMailProperties();
        p.put("mail.smtp.connectiontimeout", "10000");
        p.put("mail.smtp.timeout", "10000");
        p.put("mail.smtp.writetimeout", "10000");
        if (port == 465) p.put("mail.smtp.ssl.enable", "true");
        else if (starttls) {
            p.put("mail.smtp.starttls.enable", "true");
            p.put("mail.smtp.starttls.required", "true");
        }
        if (!username.isBlank()) {
            sender.setUsername(username);
            sender.setPassword(password);
            p.put("mail.smtp.auth", "true");
        }
    }

    public boolean configured() {
        return configured;
    }

    public boolean send(String to, String subject, String body) {
        if (!configured) return false;
        var m = new SimpleMailMessage();
        m.setFrom(from);
        m.setTo(to);
        m.setSubject(subject);
        m.setText(body);
        try {
            sender.send(m);
            return true;
        } catch (MailException e) {
            LOG.warn("Email could not be sent: {}", e.getClass().getSimpleName());
            return false;
        }
    }
}
