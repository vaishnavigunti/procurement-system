package com.infosys.procurement_system.security;

import com.infosys.procurement_system.audit.AuditAction;
import com.infosys.procurement_system.audit.AuditService;
import com.infosys.procurement_system.common.CurrentUserProvider;
import com.infosys.procurement_system.user.User;
import com.infosys.procurement_system.user.UserRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtEncoder jwtEncoder;
    private final AuditService auditService;
    private final CurrentUserProvider currentUserProvider;

    @Value("${app.jwt.expiry-minutes:120}")
    private long expiryMinutes;

    /** Checks email and password and returns a signed token. The same message is used for every failure. */
    @Transactional
    public AuthResponse login(AuthRequest request) {
        String email = request.email().trim().toLowerCase();
        User user = userRepository.findOne((root, query, cb) -> cb.equal(cb.lower(root.get("email")), email))
                .filter(User::isActive)
                .filter(u -> passwordEncoder.matches(request.password(), u.getPasswordHash()))
                .orElseThrow(() -> new BadCredentialsException("Invalid email or password."));

        long seconds = expiryMinutes * 60;
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("procurement-system")
                .subject(user.getEmail())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(seconds))
                .claim("uid", user.getId())
                .claim("role", user.getRole().getName())
                .build();
        String token = jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();

        auditService.record("USER", user.getId(), AuditAction.LOGIN, user.getFullName() + " logged in");
        return new AuthResponse(token, "Bearer", seconds, MeResponse.from(user));
    }

    public MeResponse me() {
        return MeResponse.from(currentUserProvider.requireCurrentUser());
    }
}
