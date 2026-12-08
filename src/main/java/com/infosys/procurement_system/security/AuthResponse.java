package com.infosys.procurement_system.security;

public record AuthResponse(String token, String tokenType, long expiresInSeconds, MeResponse user) {
}
