package com.leadflow.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.BindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

    @Test
    void buildsApiResponseEnvelopes() {
        ApiResponse<String> simple = ApiResponse.ok("ready");
        ApiResponse<Integer> detailed = ApiResponse.ok("Created", 42);

        assertThat(simple.success()).isTrue();
        assertThat(simple.message()).isEqualTo("OK");
        assertThat(simple.data()).isEqualTo("ready");
        assertThat(detailed.message()).isEqualTo("Created");
        assertThat(detailed.data()).isEqualTo(42);
    }

    @Test
    void handlesValidationErrorsWithFieldMap() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/campaigns");

        BindingResult bindingResult = mock(BindingResult.class);
        when(bindingResult.getFieldErrors()).thenReturn(List.of(
                new FieldError("campaign", "name", "Name is required"),
                new FieldError("campaign", "name", "Duplicate ignored")
        ));

        MethodArgumentNotValidException ex = mock(MethodArgumentNotValidException.class);
        when(ex.getBindingResult()).thenReturn(bindingResult);

        ResponseEntity<ApiError> response = handler.handleValidation(ex, request);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().code()).isEqualTo("VALIDATION_ERROR");
        assertThat(response.getBody().fieldErrors()).containsEntry("name", "Name is required");
    }

    @Test
    void handlesBusinessAndResourceNotFoundExceptions() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/campaigns/99");

        ResponseEntity<ApiError> notFound = handler.handleBusiness(
                new ResourceNotFoundException("Campaign not found"),
                request
        );
        ResponseEntity<ApiError> badRequest = handler.handleBusiness(
                new BusinessException("Invalid transition"),
                request
        );

        assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
        assertThat(notFound.getBody()).isNotNull();
        assertThat(notFound.getBody().code()).isEqualTo("RESOURCE_NOT_FOUND");
        assertThat(badRequest.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
        assertThat(badRequest.getBody().code()).isEqualTo("BUSINESS_RULE_VIOLATION");
    }

    @Test
    void handlesAuthenticationAndAccessDeniedSafely() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/users");

        ResponseEntity<ApiError> authResponse = handler.handleAuthentication(
                new BadCredentialsException("bad creds"),
                request
        );
        ResponseEntity<ApiError> deniedResponse = handler.handleAccessDenied(
                new AccessDeniedException("denied"),
                request
        );

        assertThat(authResponse.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(authResponse.getBody().code()).isEqualTo("UNAUTHORIZED");
        assertThat(deniedResponse.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(deniedResponse.getBody().code()).isEqualTo("FORBIDDEN");
    }

    @Test
    void handlesUnexpectedExceptionWithoutLeakingDetails() {
        HttpServletRequest request = mock(HttpServletRequest.class);
        when(request.getRequestURI()).thenReturn("/api/test");

        ResponseEntity<ApiError> response = handler.handleUnexpected(
                new RuntimeException("internal database secret string"),
                request
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
        assertThat(response.getBody()).isNotNull();
        assertThat(response.getBody().message()).isEqualTo("An unexpected error occurred");
    }
}
