package com.infosys.procurement_system.security;

import com.infosys.procurement_system.user.User;

/** The logged-in user as the frontend needs it. */
public record MeResponse(Long id, String employeeCode, String fullName, String email, String role,
                         Long departmentId, String departmentName) {

    public static MeResponse from(User u) {
        return new MeResponse(u.getId(), u.getEmployeeCode(), u.getFullName(), u.getEmail(),
                u.getRole().getName(), u.getDepartment().getId(), u.getDepartment().getName());
    }
}
