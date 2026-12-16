package com.corehr.hrms.employee.internal;

import java.time.LocalDate;
import java.util.UUID;

/**
 * What the API returns. A separate record (not the entity) so we decide exactly which
 * fields leave the server; tenant_id, for example, is never sent to the client.
 */
public record EmployeeResponse(
        UUID id,
        String employeeCode,
        String firstName,
        String lastName,
        String workEmail,
        LocalDate joiningDate,
        String status) {

    static EmployeeResponse from(Employee e) {
        return new EmployeeResponse(e.getId(), e.getEmployeeCode(), e.getFirstName(), e.getLastName(),
                e.getWorkEmail(), e.getJoiningDate(), e.getStatus());
    }
}
