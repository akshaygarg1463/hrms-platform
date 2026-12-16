package com.corehr.hrms.auth.internal;

public record TokenResponse(String accessToken, String tokenType, long expiresIn) {
}
