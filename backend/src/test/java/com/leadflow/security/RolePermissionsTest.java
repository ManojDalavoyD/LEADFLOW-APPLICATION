package com.leadflow.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.leadflow.user.Role;
import com.leadflow.user.User;
import org.junit.jupiter.api.Test;

class RolePermissionsTest {

    @Test
    void mapsDistinctPermissionsToAllFiveRoles() {
        assertThat(RolePermissions.permissionsFor(Role.ADMIN))
                .contains(Permission.AUDIT_VIEW, Permission.USER_STATUS_MANAGE)
                .doesNotContain(Permission.CAMPAIGN_APPROVE, Permission.QUOTE_UNDERWRITE);

        assertThat(RolePermissions.permissionsFor(Role.MARKETING_MANAGER))
                .contains(Permission.CAMPAIGN_APPROVE, Permission.USER_CREATE)
                .doesNotContain(Permission.AUDIT_VIEW, Permission.QUOTE_UNDERWRITE);

        assertThat(RolePermissions.permissionsFor(Role.CAMPAIGN_MANAGER))
                .contains(Permission.CAMPAIGN_WRITE, Permission.CONTACT_IMPORT, Permission.EMAIL_DISTRIBUTE)
                .doesNotContain(Permission.CAMPAIGN_APPROVE, Permission.USER_CREATE);

        assertThat(RolePermissions.permissionsFor(Role.SALES_AGENT))
                .contains(Permission.LEAD_WRITE, Permission.QUOTE_WRITE, Permission.CONVERSION_EXECUTE)
                .doesNotContain(Permission.QUOTE_UNDERWRITE, Permission.CAMPAIGN_WRITE);

        assertThat(RolePermissions.permissionsFor(Role.UNDERWRITER))
                .contains(Permission.QUOTE_UNDERWRITE, Permission.DASHBOARD_UNDERWRITER)
                .doesNotContain(Permission.CAMPAIGN_WRITE, Permission.LEAD_WRITE);
    }

    @Test
    void userDetailsIncludesRoleAndPermissionAuthorities() {
        User user = new User();
        user.setId(5L);
        user.setEmail("uw@leadflow.test");
        user.setPasswordHash("hash");
        user.setRole(Role.UNDERWRITER);
        user.setActive(true);

        LeadFlowUserDetails details = new LeadFlowUserDetails(user);

        assertThat(details.getAuthorities())
                .extracting("authority")
                .contains("ROLE_UNDERWRITER", "QUOTE_UNDERWRITE", "DASHBOARD_UNDERWRITER");
    }
}
