package com.leadflow.security;

import com.leadflow.user.Role;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Central mapping between application {@link Role} values and {@link Permission} authorities.
 */
public final class RolePermissions {

    private static final Map<Role, Set<Permission>> MATRIX = new EnumMap<>(Role.class);

    static {
        MATRIX.put(Role.ADMIN, EnumSet.of(
                Permission.USER_READ,
                Permission.USER_CREATE,
                Permission.USER_STATUS_MANAGE,
                Permission.CAMPAIGN_READ,
                Permission.LEAD_READ,
                Permission.DASHBOARD_ADMIN,
                Permission.AUDIT_VIEW,
                Permission.SYSTEM_SETTINGS_MANAGE
        ));

        MATRIX.put(Role.MARKETING_MANAGER, EnumSet.of(
                Permission.USER_READ,
                Permission.USER_CREATE,
                Permission.CAMPAIGN_READ,
                Permission.CAMPAIGN_APPROVE,
                Permission.LEAD_READ,
                Permission.DASHBOARD_MARKETING
        ));

        MATRIX.put(Role.CAMPAIGN_MANAGER, EnumSet.of(
                Permission.CAMPAIGN_READ,
                Permission.CAMPAIGN_WRITE,
                Permission.CONTACT_IMPORT,
                Permission.EMAIL_DISTRIBUTE,
                Permission.LEAD_READ,
                Permission.DASHBOARD_CAMPAIGN
        ));

        MATRIX.put(Role.SALES_AGENT, EnumSet.of(
                Permission.LEAD_READ,
                Permission.LEAD_WRITE,
                Permission.QUOTE_WRITE,
                Permission.CONVERSION_EXECUTE,
                Permission.DASHBOARD_SALES
        ));

        MATRIX.put(Role.UNDERWRITER, EnumSet.of(
                Permission.QUOTE_UNDERWRITE,
                Permission.DASHBOARD_UNDERWRITER
        ));
    }

    private RolePermissions() {
    }

    public static Set<Permission> permissionsFor(Role role) {
        return MATRIX.getOrDefault(role, EnumSet.noneOf(Permission.class));
    }
}
