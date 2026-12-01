package com.leadflow.email;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.common.BusinessException;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;

@ExtendWith(MockitoExtension.class)
class SmtpEmailServiceTest {

    @Mock
    private JavaMailSender mailSender;

    private SmtpEmailService emailService;

    @BeforeEach
    void setUp() {
        EmailProperties props = new EmailProperties();
        props.setFromAddress("no-reply@leadflow.test");
        props.setFromName("LeadFlow Insurance");
        emailService = new SmtpEmailService(mailSender, props);
    }

    @Test
    void sendsHtmlMimeEmailAndReturnsProviderMetadata() throws Exception {
        MimeMessage mimeMessage = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);

        EmailDispatchResult result = emailService.sendCampaignEmail(new EmailDispatchRequest(
                "asha@example.com",
                "Protect Your Family with Health Shield",
                "<html><body><h1>Health Shield</h1></body></html>"
        ));

        verify(mailSender).send(mimeMessage);
        assertThat(result.provider()).isEqualTo("MAILPIT");
        assertThat(result.providerMessageId()).isNotBlank();
        assertThat(mimeMessage.getSubject()).isEqualTo("Protect Your Family with Health Shield");
        assertThat(mimeMessage.getAllRecipients()[0].toString()).isEqualTo("asha@example.com");
    }

    @Test
    void wrapsMailExceptionsIntoBusinessException() {
        MimeMessage mimeMessage = new MimeMessage((Session) null);
        when(mailSender.createMimeMessage()).thenReturn(mimeMessage);
        doThrow(new MailSendException("SMTP unreachable")).when(mailSender).send(any(MimeMessage.class));

        assertThatThrownBy(() -> emailService.sendCampaignEmail(new EmailDispatchRequest(
                "asha@example.com",
                "Subject",
                "<p>Body</p>"
        )))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("EMAIL_DELIVERY_FAILED"));
    }
}
