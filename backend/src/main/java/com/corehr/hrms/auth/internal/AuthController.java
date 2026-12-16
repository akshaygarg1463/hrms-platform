package com.corehr.hrms.auth.internal;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
public class AuthController {

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    /** Public endpoint: company code + email + password in, signed JWT out. */
    @PostMapping("/api/v1/auth/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    /** Who am I? Read straight from the token, so the client never sends its own IDs. */
    @GetMapping("/api/v1/me")
    @SecurityRequirement(name = "bearerAuth")
    public MeResponse me(@AuthenticationPrincipal Jwt jwt) {
        return new MeResponse(
                jwt.getSubject(),
                jwt.getClaimAsString(TokenService.TENANT_ID),
                jwt.getClaimAsString(TokenService.TENANT_CODE),
                jwt.getClaimAsString(TokenService.EMPLOYEE_ID),
                jwt.getClaimAsStringList(TokenService.ROLES));
    }

    public record MeResponse(String userId, String tenantId, String tenantCode, String employeeId, List<String> roles) {
    }
}
