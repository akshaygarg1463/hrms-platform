package com.corehr.hrms.auth.internal;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/** Binds hrms.security.jwt.* from application.yml. The app refuses to start if these are missing. */
@Validated
@ConfigurationProperties(prefix = "hrms.security.jwt")
public record JwtProperties(
        @NotBlank String issuer,
        @NotBlank String secret,
        @NotNull Duration accessTokenTtl) {
}
