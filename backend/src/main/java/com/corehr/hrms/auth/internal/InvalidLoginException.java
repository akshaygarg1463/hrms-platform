package com.corehr.hrms.auth.internal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

/**
 * One message for every login failure (unknown company, unknown email, wrong password,
 * disabled account), so an attacker can't use the login form to discover which companies
 * or emails exist.
 */
class InvalidLoginException extends ErrorResponseException {

    InvalidLoginException() {
        super(HttpStatus.UNAUTHORIZED, problem(), null);
    }

    private static ProblemDetail problem() {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED,
                "Company code, email or password is incorrect");
        pd.setTitle("Login failed");
        pd.setProperty("code", "INVALID_CREDENTIALS");
        return pd;
    }
}
