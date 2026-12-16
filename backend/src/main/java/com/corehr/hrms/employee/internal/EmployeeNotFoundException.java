package com.corehr.hrms.employee.internal;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.ErrorResponseException;

import java.util.UUID;

/**
 * Becomes a 404 problem+json response.
 *
 * <p>Security detail: an employee of another company gets exactly the same 404 as an ID that
 * doesn't exist at all. Answering 403 there would confirm the ID is real somewhere.
 */
class EmployeeNotFoundException extends ErrorResponseException {

    EmployeeNotFoundException(UUID id) {
        super(HttpStatus.NOT_FOUND, problem(id), null);
    }

    private static ProblemDetail problem(UUID id) {
        ProblemDetail pd = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, "No employee with id " + id);
        pd.setTitle("Employee not found");
        pd.setProperty("code", "EMPLOYEE_NOT_FOUND");
        return pd;
    }
}
