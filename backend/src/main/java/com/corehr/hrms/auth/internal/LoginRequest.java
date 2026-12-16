package com.corehr.hrms.auth.internal;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * companyCode is how the mobile app identifies the company (entered once and stored).
 * The web app will derive it from the subdomain, e.g. acme.yourhr.com -> "acme".
 */
public record LoginRequest(
        @NotBlank @Size(max = 63) String companyCode,
        @NotBlank @Email @Size(max = 254) String email,
        @NotBlank @Size(max = 200) String password) {
}
