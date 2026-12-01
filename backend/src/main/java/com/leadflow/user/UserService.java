package com.leadflow.user;

import com.leadflow.audit.AuditService;
import com.leadflow.common.BusinessException;
import com.leadflow.common.PageResponse;
import com.leadflow.common.ResourceNotFoundException;
import com.leadflow.security.LeadFlowUserDetails;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Enforces organizational role hierarchy, user lifecycle management, and audit logging.
 */
@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);
    private static final Set<Role> ADMIN_CREATABLE_ROLES = EnumSet.of(Role.MARKETING_MANAGER, Role.UNDERWRITER);
    private static final Set<Role> MARKETING_TEAM_ROLES = EnumSet.of(Role.CAMPAIGN_MANAGER, Role.SALES_AGENT);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuditService auditService;

    public UserService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            AuditService auditService
    ) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.auditService = auditService;
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDto> listUsers(
            LeadFlowUserDetails actor,
            Role roleFilter,
            Boolean activeFilter,
            int page,
            int size
    ) {
        Set<Role> visibleRoles = visibleRolesFor(actor.getRole());
        if (roleFilter != null && !visibleRoles.contains(roleFilter)) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You cannot view users with role " + roleFilter);
        }

        Set<Role> targetRoles = roleFilter != null ? EnumSet.of(roleFilter) : visibleRoles;
        Pageable pageable = PageRequest.of(
                Math.max(page, 0),
                Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Direction.ASC, "id")
        );

        Page<User> usersPage = activeFilter == null
                ? userRepository.findByRoleIn(targetRoles, pageable)
                : userRepository.findByRoleInAndActive(targetRoles, activeFilter, pageable);

        return PageResponse.from(usersPage.map(UserDto::from));
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(LeadFlowUserDetails actor, Long userId) {
        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        if (!visibleRolesFor(actor.getRole()).contains(target.getRole())) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "You do not have access to this user");
        }
        return UserDto.from(target);
    }

    @Transactional
    public UserDto createUser(LeadFlowUserDetails actor, CreateUserRequest request) {
        validateCreationAuthority(actor.getRole(), request.role());

        String normalizedEmail = request.email().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(normalizedEmail)) {
            throw new BusinessException(HttpStatus.CONFLICT, "EMAIL_ALREADY_EXISTS", "An account with this email already exists");
        }

        User manager = resolveManager(actor, request.role(), request.managerId());

        User user = new User();
        user.setFullName(request.fullName().trim());
        user.setEmail(normalizedEmail);
        user.setPasswordHash(passwordEncoder.encode(request.password()));
        user.setPhone(request.phone() != null && !request.phone().isBlank() ? request.phone().trim() : null);
        user.setRole(request.role());
        user.setManager(manager);
        user.setActive(true);

        User saved = userRepository.save(user);

        Map<String, Object> auditValues = new LinkedHashMap<>();
        auditValues.put("email", saved.getEmail());
        auditValues.put("fullName", saved.getFullName());
        auditValues.put("role", saved.getRole().name());
        auditValues.put("active", saved.isActive());
        auditValues.put("managerId", manager != null ? manager.getId() : null);

        auditService.record(actor.getId(), "USER", saved.getId(), "USER_CREATED", null, auditValues);
        log.info("Created user id={} role={} by actorId={}", saved.getId(), saved.getRole(), actor.getId());
        return UserDto.from(saved);
    }

    @Transactional
    public UserDto updateUserStatus(LeadFlowUserDetails actor, Long userId, UpdateUserStatusRequest request) {
        if (actor.getRole() != Role.ADMIN) {
            throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "Only ADMIN can change user activation status");
        }

        boolean nextActive = Boolean.TRUE.equals(request.active());
        if (actor.getId().equals(userId) && !nextActive) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "CANNOT_DEACTIVATE_SELF", "Admin cannot deactivate their own account");
        }

        User target = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        boolean previousActive = target.isActive();
        target.setActive(nextActive);
        User saved = userRepository.save(target);

        auditService.record(
                actor.getId(),
                "USER",
                saved.getId(),
                "USER_STATUS_CHANGED",
                Map.of("active", previousActive),
                Map.of("active", saved.isActive())
        );
        log.info("Updated user id={} active={} by actorId={}", saved.getId(), saved.isActive(), actor.getId());
        return UserDto.from(saved);
    }

    private Set<Role> visibleRolesFor(Role actorRole) {
        return switch (actorRole) {
            case ADMIN -> EnumSet.allOf(Role.class);
            case MARKETING_MANAGER -> MARKETING_TEAM_ROLES;
            default -> throw new BusinessException(HttpStatus.FORBIDDEN, "FORBIDDEN", "User directory access is forbidden");
        };
    }

    private void validateCreationAuthority(Role actorRole, Role targetRole) {
        if (actorRole == Role.ADMIN && ADMIN_CREATABLE_ROLES.contains(targetRole)) {
            return;
        }
        if (actorRole == Role.MARKETING_MANAGER && MARKETING_TEAM_ROLES.contains(targetRole)) {
            return;
        }
        throw new BusinessException(
                HttpStatus.FORBIDDEN,
                "ROLE_CREATION_FORBIDDEN",
                actorRole + " is not permitted to create accounts with role " + targetRole
        );
    }

    private User resolveManager(LeadFlowUserDetails actor, Role targetRole, Long requestedManagerId) {
        if (actor.getRole() == Role.MARKETING_MANAGER && requestedManagerId == null) {
            return userRepository.findById(actor.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Manager account not found"));
        }
        if (requestedManagerId == null) {
            return null;
        }
        if (!MARKETING_TEAM_ROLES.contains(targetRole)) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_MANAGER", "Only Campaign Managers and Sales Agents have a marketing manager");
        }
        User manager = userRepository.findById(requestedManagerId)
                .orElseThrow(() -> new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_MANAGER", "Specified manager was not found"));
        if (manager.getRole() != Role.MARKETING_MANAGER || !manager.isActive()) {
            throw new BusinessException(HttpStatus.BAD_REQUEST, "INVALID_MANAGER", "Manager must be an active MARKETING_MANAGER");
        }
        return manager;
    }
}
