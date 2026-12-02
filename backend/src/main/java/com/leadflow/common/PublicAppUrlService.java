package com.leadflow.common;

import com.leadflow.audit.AuditService;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Map;
import java.util.Locale;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.EnvironmentAware;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Supplies trusted customer-facing application links from an admin-managed database setting.
 * Request Host headers are never used to construct email links.
 */
@Service
public class PublicAppUrlService implements EnvironmentAware {

    public static final String SETTING_KEY = "PUBLIC_APP_URL";

    private final SystemSettingRepository systemSettingRepository;
    private final AuditService auditService;
    private final String defaultUrl;
    private Environment environment;

    public PublicAppUrlService(
            SystemSettingRepository systemSettingRepository,
            AuditService auditService,
            @Value("${app.frontend.url:http://localhost:5173}") String defaultUrl
    ) {
        this.systemSettingRepository = systemSettingRepository;
        this.auditService = auditService;
        this.defaultUrl = stripTrailingSlash(defaultUrl);
    }

    @Override
    public void setEnvironment(Environment environment) {
        this.environment = environment;
    }

    @Transactional(readOnly = true)
    public String getPublicAppUrl() {
        return systemSettingRepository.findBySettingKey(SETTING_KEY)
                .map(SystemSetting::getSettingValue)
                .map(value -> value.get("url"))
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(this::validateAndNormalize)
                .orElse(defaultUrl);
    }

    @Transactional
    public PublicAppUrlResponse updatePublicAppUrl(String candidate, Long actorId) {
        String normalized = validateAndNormalize(candidate);
        SystemSetting setting = systemSettingRepository.findBySettingKeyForUpdate(SETTING_KEY)
                .orElseGet(SystemSetting::new);
        String oldUrl = setting.getSettingValue().get("url") instanceof String current
                ? current
                : defaultUrl;

        setting.setSettingKey(SETTING_KEY);
        setting.setSettingValue(Map.of("url", normalized));
        setting.setUpdatedBy(actorId);
        systemSettingRepository.save(setting);
        auditService.record(
                actorId,
                "SYSTEM_SETTING",
                setting.getId(),
                "PUBLIC_APP_URL_UPDATED",
                Map.of("url", oldUrl),
                Map.of("url", normalized)
        );
        return new PublicAppUrlResponse(normalized);
    }

    String validateAndNormalize(String candidate) {
        if (candidate == null || candidate.isBlank()) {
            throw invalidUrl();
        }

        try {
            URI uri = new URI(candidate.trim());
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            boolean localProfile = environment != null && environment.acceptsProfiles(Profiles.of("local"));
            if ((!scheme.equals("https") && !(localProfile && scheme.equals("http")))
                    || uri.getHost() == null
                    || uri.getRawUserInfo() != null
                    || uri.getRawQuery() != null
                    || uri.getRawFragment() != null
                    || (uri.getRawPath() != null && !uri.getRawPath().isEmpty() && !uri.getRawPath().equals("/"))) {
                throw invalidUrl();
            }
            if (!localProfile && isLoopbackHost(uri.getHost())) {
                throw invalidUrl();
            }

            return new URI(scheme, null, uri.getHost(), uri.getPort(), null, null, null).toASCIIString();
        } catch (URISyntaxException ex) {
            throw invalidUrl();
        }
    }

    private boolean isLoopbackHost(String host) {
        return host.equalsIgnoreCase("localhost") || host.equals("127.0.0.1") || host.equals("::1");
    }

    private BusinessException invalidUrl() {
        return new BusinessException(
                org.springframework.http.HttpStatus.BAD_REQUEST,
                "INVALID_PUBLIC_APP_URL",
                "Enter an HTTPS origin without a path, query, or fragment"
        );
    }

    private String stripTrailingSlash(String url) {
        if (url == null || url.isBlank()) {
            return "http://localhost:5173";
        }
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }
}
