package com.infosys.procurement_system.security;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record AuthRequest(@NotBlank @Email String email, @NotBlank String password) {
}
