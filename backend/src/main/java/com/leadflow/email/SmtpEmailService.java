package com.leadflow.email;

import com.leadflow.common.BusinessException;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatus;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

/**
 * Spring Mail SMTP implementation of {@link EmailService} targeting Mailpit in local development.
 */
@Service
@EnableConfigurationProperties(EmailProperties.class)
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp", matchIfMissing = true)
public class SmtpEmailService implements EmailService {

    private final JavaMailSender mailSender;
    private final EmailProperties properties;

    public SmtpEmailService(JavaMailSender mailSender, EmailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public EmailDispatchResult sendCampaignEmail(EmailDispatchRequest request) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, false, StandardCharsets.UTF_8.name());
            helper.setFrom(properties.getFromAddress(), properties.getFromName());
            helper.setTo(request.toEmail());
            helper.setSubject(request.subject());
            helper.setText(request.htmlBody(), true);

            mailSender.send(message);
            String messageId = message.getMessageID();
            if (messageId == null || messageId.isBlank()) {
                messageId = "smtp-" + UUID.randomUUID();
            }
            return new EmailDispatchResult(properties.getSmtpProviderName(), messageId);
        } catch (MessagingException | UnsupportedEncodingException | MailException ex) {
            throw new BusinessException(
                    HttpStatus.BAD_GATEWAY,
                    "EMAIL_DELIVERY_FAILED",
                    "Failed to send campaign email via SMTP"
            );
        }
    }
}
