package com.infosys.procurement_system.security;

import jakarta.validation.constraints.NotBlank;

public record DemoLoginRequest(@NotBlank String role) {
}
