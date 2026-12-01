package com.leadflow.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.leadflow.common.BusinessException;
import com.leadflow.security.JwtProperties;
import com.leadflow.security.JwtService;
import com.leadflow.security.LeadFlowUserDetails;
import com.leadflow.user.Role;
import com.leadflow.user.User;
import com.leadflow.user.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private AuthenticationManager authenticationManager;
    private UserRepository userRepository;
    private PasswordEncoder passwordEncoder;
    private JwtService jwtService;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        authenticationManager = mock(AuthenticationManager.class);
        userRepository = mock(UserRepository.class);
        passwordEncoder = new BCryptPasswordEncoder();
        jwtService = new JwtService(new JwtProperties("unit-test-secret-key-at-least-32-characters-long", 3600));
        authService = new AuthService(authenticationManager, userRepository, passwordEncoder, jwtService);
    }

    @Test
    void loginReturnsSignedJwtForActiveUser() {
        User user = activeUser();
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(mock(UsernamePasswordAuthenticationToken.class));
        when(userRepository.findByEmailIgnoreCase("admin@leadflow.local")).thenReturn(Optional.of(user));

        LoginResponse response = authService.login(new LoginRequest(" ADMIN@leadflow.local ", "LeadFlow@123"));

        assertThat(response.token()).isNotBlank();
        assertThat(response.expiresIn()).isEqualTo(3600L);
        assertThat(response.user().email()).isEqualTo("admin@leadflow.local");
        assertThat(response.user().role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void loginRejectsInvalidCredentialsAndInactiveAccounts() {
        when(authenticationManager.authenticate(any()))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThatThrownBy(() -> authService.login(new LoginRequest("admin@leadflow.local", "wrong")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));

        doThrow(new DisabledException("Disabled"))
                .when(authenticationManager).authenticate(any());

        assertThatThrownBy(() -> authService.login(new LoginRequest("inactive@leadflow.local", "LeadFlow@123")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getStatus()).isEqualTo(HttpStatus.FORBIDDEN));
    }

    @Test
    void changePasswordValidatesCurrentPasswordAndHashesNewPassword() {
        User user = activeUser();
        LeadFlowUserDetails principal = new LeadFlowUserDetails(user);
        when(userRepository.findById(1L)).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> authService.changePassword(principal, new ChangePasswordRequest("wrong", "NewPass@123")))
                .isInstanceOf(BusinessException.class)
                .satisfies(ex -> assertThat(((BusinessException) ex).getCode()).isEqualTo("INVALID_CURRENT_PASSWORD"));

        authService.changePassword(principal, new ChangePasswordRequest("LeadFlow@123", "NewPass@123"));

        verify(userRepository).save(user);
        assertThat(passwordEncoder.matches("NewPass@123", user.getPasswordHash())).isTrue();
    }

    private User activeUser() {
        User user = new User();
        user.setId(1L);
        user.setFullName("LeadFlow Admin");
        user.setEmail("admin@leadflow.local");
        user.setPasswordHash(passwordEncoder.encode("LeadFlow@123"));
        user.setRole(Role.ADMIN);
        user.setActive(true);
        return user;
    }
}
