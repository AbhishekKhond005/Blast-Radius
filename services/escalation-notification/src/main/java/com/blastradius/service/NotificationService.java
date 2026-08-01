package com.blastradius.service;

import com.blastradius.dto.NotificationRequest;
import com.blastradius.dto.NotificationResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    private final JavaMailSender mailSender;

    public NotificationService(JavaMailSender mailSender) {
        this.mailSender = mailSender;
    }

    public NotificationResponse send(NotificationRequest request) {
        log.info("Notification request: type={}, severity={}, subject='{}'",
                request.getType(), request.getSeverity(), request.getSubject());

        if ("EMAIL".equalsIgnoreCase(request.getType()) || request.getRecipient() != null) {
            try {
                SimpleMailMessage message = new SimpleMailMessage();
                message.setTo(request.getRecipient());
                message.setSubject("[BlastRadius] " + request.getSubject());
                message.setText(request.getMessage());
                mailSender.send(message);
                log.info("Email sent to {}", request.getRecipient());
                return new NotificationResponse(true, "Email sent to " + request.getRecipient());
            } catch (Exception e) {
                log.warn("Failed to send email (Mailhog not running?): {}", e.getMessage());
                // Fall through to log-based notification
            }
        }

        // Always log the notification
        log.info("=== NOTIFICATION ===");
        log.info("Subject: {}", request.getSubject());
        log.info("Message: {}", request.getMessage());
        log.info("Severity: {}", request.getSeverity());
        log.info("Incident: {}", request.getIncidentId());
        log.info("===================");

        return new NotificationResponse(true, "Notification logged");
    }
}