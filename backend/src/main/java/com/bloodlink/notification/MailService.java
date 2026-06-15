package com.bloodlink.notification;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/**
 * Transactional auth emails (verification, password reset) sent directly and async.
 * Domain notifications go through the outbox dispatcher instead (Part 2) — auth
 * emails are deliberately simple because they happen before a user fully exists.
 * Dev/demo SMTP is MailHog (see infra/docker-compose.yml).
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class MailService {

    private final JavaMailSender mailSender;

    @Value("${bloodlink.mail.from}")
    private String from;

    @Value("${bloodlink.mail.frontend-base-url}")
    private String frontendBaseUrl;

    @Async
    public void sendVerificationEmail(String to, String rawToken) {
        String link = frontendBaseUrl + "/verify-email?token=" + rawToken;
        send(to, "Verify your BloodLink account",
                """
                Welcome to BloodLink AI!

                Confirm your email address to activate your account (link valid for 24 hours):

                %s

                If you did not create this account, you can ignore this email.
                """.formatted(link));
    }

    @Async
    public void sendPasswordResetEmail(String to, String rawToken) {
        String link = frontendBaseUrl + "/reset-password?token=" + rawToken;
        send(to, "Reset your BloodLink password",
                """
                A password reset was requested for your account (link valid for 1 hour):

                %s

                If you did not request this, no action is needed — your password is unchanged.
                """.formatted(link));
    }

    @Async
    public void sendAccountLockedEmail(String to) {
        send(to, "BloodLink security notice: account temporarily locked",
                """
                Your account was locked for 15 minutes after repeated failed sign-in attempts.

                If this wasn't you, we recommend resetting your password once the lock expires.
                """);
    }

    private void send(String to, String subject, String body) {
        try {
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(from);
            message.setTo(to);
            message.setSubject(subject);
            message.setText(body);
            mailSender.send(message);
        } catch (Exception e) {
            // Mail failure must never break an auth flow; the user can hit "resend".
            log.error("Failed to send mail '{}' to {}", subject, to, e);
        }
    }
}
