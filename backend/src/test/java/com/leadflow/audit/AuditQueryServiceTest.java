package com.leadflow.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.leadflow.common.PageResponse;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;

@ExtendWith(MockitoExtension.class)
class AuditQueryServiceTest {

    @Mock
    private AuditLogRepository auditLogRepository;

    @Mock
    private UserRepository userRepository;

    private AuditQueryService service;

    @BeforeEach
    void setUp() {
        service = new AuditQueryService(auditLogRepository, userRepository);
    }

    @Test
    void searchRedactsSensitiveFieldsAndResolvesActorNames() {
        AuditLog log = new AuditLog();
        log.setActorUserId(1L);
        log.setEntityType("USER");
        log.setEntityId(5L);
        log.setAction("USER_CREATED");
        log.setOldValues(null);
        log.setNewValues(Map.of(
                "role", "SALES_AGENT",
                "passwordHash", "secret-bcrypt",
                "email", "agent@example.com"));

        User admin = new User();
        admin.setId(1L);
        admin.setFullName("Admin User");

        when(auditLogRepository.searchAuditLogs(eq("USER"), eq(null), eq(null), eq(null), eq(null), any()))
                .thenReturn(new PageImpl<>(List.of(log)));
        when(userRepository.findAllById(any())).thenReturn(List.of(admin));

        PageResponse<AuditLogDto> page = service.search("USER", null, null, null, null, 0, 15);

        assertThat(page.items()).hasSize(1);
        AuditLogDto dto = page.items().getFirst();
        assertThat(dto.actorName()).isEqualTo("Admin User");
        assertThat(dto.newValues().get("role")).isEqualTo("SALES_AGENT");
        assertThat(dto.newValues().get("passwordHash")).isEqualTo("[REDACTED]");
        assertThat(dto.newValues().get("email")).isEqualTo("[REDACTED]");
    }
}
