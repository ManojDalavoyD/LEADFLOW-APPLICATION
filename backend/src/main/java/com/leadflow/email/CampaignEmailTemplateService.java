package com.leadflow.email;

import com.leadflow.common.PublicAppUrlService;
import com.leadflow.product.ProductCode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/**
 * Renders responsive, branded HTML campaign emails for Health, Motor, and Life products.
 */
@Service
public class CampaignEmailTemplateService {

    private static final Map<ProductCode, ProductCopy> PRODUCT_COPY = new EnumMap<>(ProductCode.class);

    static {
        PRODUCT_COPY.put(
                ProductCode.HEALTH,
                new ProductCopy("Health Shield Insurance", "Comprehensive cashless hospitalization & family wellness cover.")
        );
        PRODUCT_COPY.put(
                ProductCode.MOTOR,
                new ProductCopy("Motor Protect Insurance", "Instant IDV protection, roadside assistance, and zero-dep options.")
        );
        PRODUCT_COPY.put(
                ProductCode.LIFE,
                new ProductCopy("Life Secure Term Plan", "High-value pure term protection to secure your family's future.")
        );
    }

    private final Supplier<String> publicAppUrlSupplier;

    @Autowired
    public CampaignEmailTemplateService(PublicAppUrlService publicAppUrlService) {
        this.publicAppUrlSupplier = publicAppUrlService::getPublicAppUrl;
    }

    CampaignEmailTemplateService(String frontendBaseUrl) {
        this.publicAppUrlSupplier = () -> frontendBaseUrl;
    }

    public String buildSubject(ProductCode productCode, String campaignName) {
        ProductCopy copy = PRODUCT_COPY.getOrDefault(productCode, PRODUCT_COPY.get(ProductCode.HEALTH));
        return copy.productName() + " — " + campaignName;
    }

    public String renderCampaignHtml(CampaignEmailTemplateRequest request) {
        String frontendBaseUrl = stripTrailingSlash(publicAppUrlSupplier.get());
        ProductCopy copy = PRODUCT_COPY.getOrDefault(request.productCode(), PRODUCT_COPY.get(ProductCode.HEALTH));
        String safeName = HtmlUtils.htmlEscape(nonBlankOrDefault(request.recipientName(), "Valued Customer"));
        String safeCampaignName = HtmlUtils.htmlEscape(nonBlankOrDefault(request.campaignName(), "Insurance Offer"));
        String safeDescription = HtmlUtils.htmlEscape(nonBlankOrDefault(request.description(), copy.tagline()));
        String safeProductName = HtmlUtils.htmlEscape(copy.productName());
        String safeProductTagline = HtmlUtils.htmlEscape(copy.tagline());

        String responseUrl = frontendBaseUrl + "/c/" + urlEncode(request.campaignCode())
                + "?key=" + urlEncode(request.responseToken());
        String unsubscribeUrl = frontendBaseUrl + "/unsubscribe?token=" + urlEncode(request.unsubscribeToken());

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                  <meta charset="UTF-8" />
                  <meta name="viewport" content="width=device-width, initial-scale=1.0" />
                  <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:#F7F4EC;font-family:Arial,Helvetica,sans-serif;color:#1F2937;">
                  <table role="presentation" width="100%%" cellspacing="0" cellpadding="0" style="background-color:#F7F4EC;padding:24px 12px;">
                    <tr>
                      <td align="center">
                        <table role="presentation" width="600" cellspacing="0" cellpadding="0" style="max-width:600px;width:100%%;background-color:#FFFEFA;border:1px solid #E5E7EB;border-radius:8px;overflow:hidden;">
                          <tr>
                            <td style="background-color:#244A73;padding:20px 24px;color:#FFFFFF;">
                              <div style="font-size:20px;font-weight:700;letter-spacing:0.3px;">LeadFlow Insurance</div>
                              <div style="font-size:13px;color:#DCEAF5;margin-top:4px;">%s</div>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:24px;">
                              <span style="display:inline-block;background-color:#DCEAF5;color:#244A73;font-size:12px;font-weight:700;padding:4px 10px;border-radius:999px;">%s</span>
                              <h1 style="margin:14px 0 10px;font-size:22px;color:#244A73;">%s</h1>
                              <p style="margin:0 0 12px;font-size:15px;line-height:1.5;">Hello %s,</p>
                              <p style="margin:0 0 16px;font-size:15px;line-height:1.5;">%s</p>
                              <p style="margin:0 0 22px;font-size:14px;line-height:1.5;color:#4B5563;">%s</p>
                              <table role="presentation" cellspacing="0" cellpadding="0">
                                <tr>
                                  <td style="border-radius:6px;background-color:#244A73;">
                                    <a href="%s" style="display:inline-block;padding:12px 22px;color:#FFFFFF;text-decoration:none;font-weight:700;font-size:15px;">Explore &amp; Request Quote</a>
                                  </td>
                                </tr>
                              </table>
                            </td>
                          </tr>
                          <tr>
                            <td style="padding:16px 24px;background-color:#F3F4F6;border-top:1px solid #E5E7EB;font-size:12px;color:#6B7280;line-height:1.5;">
                              You received this message from LeadFlow Insurance.
                              If you prefer not to receive future campaign emails, you can
                              <a href="%s" style="color:#244A73;text-decoration:underline;">unsubscribe here</a>.
                            </td>
                          </tr>
                        </table>
                      </td>
                    </tr>
                  </table>
                </body>
                </html>
                """.formatted(
                safeCampaignName,
                safeProductName,
                HtmlUtils.htmlEscape(request.productCode().name()),
                safeCampaignName,
                safeName,
                safeDescription,
                safeProductTagline,
                HtmlUtils.htmlEscape(responseUrl),
                HtmlUtils.htmlEscape(unsubscribeUrl)
        );
    }

    private String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "http://localhost:5173";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private String nonBlankOrDefault(String value, String fallback) {
        return value != null && !value.isBlank() ? value.trim() : fallback;
    }

    private String urlEncode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private record ProductCopy(String productName, String tagline) {
    }
}
