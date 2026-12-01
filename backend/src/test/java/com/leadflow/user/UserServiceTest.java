package com.leadflow.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.security.LeadFlowUserDetails;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserServiceTest {

    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private AuditService auditService;
    private UserService userService;

    @BeforeEach
    void setUp() {
        userRepository = mock(UserRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        auditService = mock(AuditService.class);
        userService = new UserService(userRepository, passwordEncoder, auditService);
    }

    @Test
    void adminCreatesUnderwriterAndRecordsAuditLog() {
        LeadFlowUserDetails admin = principal(1L, Role.ADMIN);
        when(userRepository.existsByEmailIgnoreCase("uw@leadflow.test")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(10L);
            return u;
        });

        UserDto created = userService.createUser(admin, new CreateUserRequest(
                "Priya Underwriter",
                "UW@leadflow.test",
                "StrongPass@123",
                "+919000000009",
                Role.UNDERWRITER,
                null
        ));

        assertThat(created.id()).isEqualTo(10L);
        assertThat(created.email()).isEqualTo("uw@leadflow.test");
        assertThat(created.role()).isEqualTo(Role.UNDERWRITER);
        verify(auditService).record(eq(1L), eq("USER"), eq(10L), eq("USER_CREATED"), eq(null), any());
    }

    @Test
    void rejectsForbiddenRoleCreationAndSelfDeactivation() {
        LeadFlowUserDetails marketingManager = principal(2L, Role.MARKETING_MANAGER);
        assertThatThrownBy(() -> userService.createUser(marketingManager, new CreateUserRequest(
                "Rogue Admin",
                "rogue@leadflow.test",
                "StrongPass@123",
                null,
                Role.ADMIN,
                null
        )))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));

        LeadFlowUserDetails admin = principal(1L, Role.ADMIN);
        assertThatThrownBy(() -> userService.updateUserStatus(admin, 1L, new UpdateUserStatusRequest(false)))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("CANNOT_DEACTIVATE_SELF"));
    }

    @Test
    void rejectsDuplicateEmail() {
        LeadFlowUserDetails admin = principal(1L, Role.ADMIN);
        when(userRepository.existsByEmailIgnoreCase("dup@leadflow.test")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(admin, new CreateUserRequest(
                "Dup User",
                "dup@leadflow.test",
                "StrongPass@123",
                null,
                Role.MARKETING_MANAGER,
                null
        )))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.CONFLICT));
    }

    @Test
    void marketingManagerAutoAssignsSelfAsManagerWhenCreatingSalesAgent() {
        User mmUser = new User();
        mmUser.setId(2L);
        mmUser.setFullName("Maya MM");
        mmUser.setEmail("mm@leadflow.test");
        mmUser.setPasswordHash("hash");
        mmUser.setRole(Role.MARKETING_MANAGER);
        mmUser.setActive(true);

        LeadFlowUserDetails mmPrincipal = new LeadFlowUserDetails(mmUser);
        when(userRepository.existsByEmailIgnoreCase("agent@leadflow.test")).thenReturn(false);
        when(userRepository.findById(2L)).thenReturn(Optional.of(mmUser));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(20L);
            return u;
        });

        UserDto created = userService.createUser(mmPrincipal, new CreateUserRequest(
                "Agent X",
                "agent@leadflow.test",
                "StrongPass@123",
                null,
                Role.SALES_AGENT,
                null
        ));

        assertThat(created.managerId()).isEqualTo(2L);
        assertThat(created.managerName()).isEqualTo("Maya MM");
    }

    private LeadFlowUserDetails principal(Long id, Role role) {
        User user = new User();
        user.setId(id);
        user.setFullName(role.name());
        user.setEmail(role.name().toLowerCase() + "@leadflow.test");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setActive(true);
        return new LeadFlowUserDetails(user);
    }
}
