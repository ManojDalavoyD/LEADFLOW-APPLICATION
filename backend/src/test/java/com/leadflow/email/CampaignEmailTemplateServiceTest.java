package com.leadflow.email;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadflow.product.ProductCode;
import org.junit.jupiter.api.Test;

class CampaignEmailTemplateServiceTest {

    private final CampaignEmailTemplateService templateService =
            new CampaignEmailTemplateService("http://localhost:5173/");

    @Test
    void rendersResponsiveHtmlForHealthMotorAndLifeWithSafeLinks() {
        for (ProductCode productCode : ProductCode.values()) {
            String html = templateService.renderCampaignHtml(new CampaignEmailTemplateRequest(
                    productCode,
                    "LF-TST-2026-001",
                    "Q2 Campaign",
                    "Special coverage options",
                    "Asha Nair",
                    "respToken123",
                    "unsubToken456"
            ));

            assertThat(html).contains("LeadFlow Insurance");
            assertThat(html).contains(productCode.name());
            assertThat(html).contains("Q2 Campaign");
            assertThat(html).contains("Hello Asha Nair,");
            assertThat(html).contains("http://localhost:5173/c/LF-TST-2026-001?key=respToken123");
            assertThat(html).contains("http://localhost:5173/unsubscribe?token=unsubToken456");
            assertThat(html).doesNotContain("98765");
        }
    }

    @Test
    void escapesHtmlInCampaignAndRecipientFields() {
        String html = templateService.renderCampaignHtml(new CampaignEmailTemplateRequest(
                ProductCode.HEALTH,
                "LF-HLT-2026-002",
                "<script>alert(1)</script>",
                "Safe <b>desc</b>",
                "User & Co",
                "tok1",
                "tok2"
        ));

        assertThat(html).doesNotContain("<script>alert(1)</script>");
        assertThat(html).contains("&lt;script&gt;alert(1)&lt;/script&gt;");
        assertThat(html).contains("Hello User &amp; Co,");
    }
}
