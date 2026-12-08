package com.infosys.procurement_system.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.infosys.procurement_system.TestData;
import com.infosys.procurement_system.audit.AuditService;
import com.infosys.procurement_system.common.CurrentUserProvider;
import com.infosys.procurement_system.user.User;
import com.infosys.procurement_system.user.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.util.ReflectionTestUtils;

/** Login must accept only an active user with the right password, and the token must carry id and role. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AuthServiceTest {

    @Mock UserRepository userRepository;
    @Mock PasswordEncoder passwordEncoder;
    @Mock JwtEncoder jwtEncoder;
    @Mock AuditService auditService;
    @Mock CurrentUserProvider currentUserProvider;
    @InjectMocks AuthService service;

    User ravi;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        ReflectionTestUtils.setField(service, "expiryMinutes", 60L);
        ravi = TestData.user(2, "Ravi Manager", TestData.role(2, "MANAGER"),
                TestData.department(1, "Information Technology", "1000000"));
        when(userRepository.findOne(any(Specification.class))).thenReturn(Optional.of(ravi));
        when(passwordEncoder.matches("Password@123", "hash")).thenReturn(true);
        Jwt token = Jwt.withTokenValue("signed-token").header("alg", "HS256").claim("sub", "x")
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
        when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(token);
    }

    @Test
    void aCorrectLoginReturnsATokenCarryingTheUserIdAndRole() {
        AuthResponse response = service.login(new AuthRequest("Ravi.Manager@test.local", "Password@123"));

        assertThat(response.token()).isEqualTo("signed-token");
        assertThat(response.tokenType()).isEqualTo("Bearer");
        assertThat(response.expiresInSeconds()).isEqualTo(3600);
        assertThat(response.user().role()).isEqualTo("MANAGER");

        ArgumentCaptor<JwtEncoderParameters> parameters = ArgumentCaptor.forClass(JwtEncoderParameters.class);
        verify(jwtEncoder).encode(parameters.capture());
        assertThat(((Number) parameters.getValue().getClaims().getClaim("uid")).longValue()).isEqualTo(2L);
        assertThat((String) parameters.getValue().getClaims().getClaim("role")).isEqualTo("MANAGER");
        verify(auditService).record(anyString(), any(), any(), anyString());
    }

    @Test
    void aWrongPasswordIsRefused() {
        assertThatThrownBy(() -> service.login(new AuthRequest("ravi.manager@test.local", "wrong")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password.");
    }

    @Test
    @SuppressWarnings("unchecked")
    void anUnknownEmailGetsTheSameMessageAsAWrongPassword() {
        when(userRepository.findOne(any(Specification.class))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login(new AuthRequest("nobody@test.local", "Password@123")))
                .isInstanceOf(BadCredentialsException.class)
                .hasMessage("Invalid email or password.");
    }

    @Test
    void aDeactivatedUserCannotLogIn() {
        ravi.setActive(false);

        assertThatThrownBy(() -> service.login(new AuthRequest("ravi.manager@test.local", "Password@123")))
                .isInstanceOf(BadCredentialsException.class);
    }
}
