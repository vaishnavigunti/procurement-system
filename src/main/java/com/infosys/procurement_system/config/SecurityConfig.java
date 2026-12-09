package com.infosys.procurement_system.config;

import com.nimbusds.jose.jwk.source.ImmutableSecret;
import com.infosys.procurement_system.security.SecurityErrorHandlers;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

/**
 * Stateless JWT security. Login returns a token; every other call must carry it.
 * Coarse rules for master data live here in one place; business rules stay in the services.
 */
@Configuration
public class SecurityConfig {

    private final SecretKey key;
    private final String[] allowedOrigins;

    public SecurityConfig(
            @Value("${app.jwt.secret:dev-only-secret-change-me-please-32-bytes-min-length}") String secret,
            @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000}") String origins) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.allowedOrigins = Arrays.stream(origins.split(",")).map(String::trim).toArray(String[]::new);
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, SecurityErrorHandlers errorHandlers) throws Exception {
        JwtGrantedAuthoritiesConverter authorities = new JwtGrantedAuthoritiesConverter();
        authorities.setAuthoritiesClaimName("role");
        authorities.setAuthorityPrefix("ROLE_");
        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authorities);

        http.csrf(AbstractHttpConfigurer::disable)
            .cors(Customizer.withDefaults())
            .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(e -> e.authenticationEntryPoint(errorHandlers).accessDeniedHandler(errorHandlers))
            .authorizeHttpRequests(a -> a
                .requestMatchers("/api/v1/auth/login", "/api/v1/auth/demo-login", "/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**",
                        "/actuator/health", "/actuator/info", "/error").permitAll()
                .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                .requestMatchers("/api/v1/users/**", "/api/v1/audit-logs/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/departments/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/v1/departments/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/departments/**").hasRole("ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/v1/categories/**").hasAnyRole("ADMIN", "PROCUREMENT_OFFICER")
                .requestMatchers(HttpMethod.PUT, "/api/v1/categories/**").hasAnyRole("ADMIN", "PROCUREMENT_OFFICER")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/categories/**").hasAnyRole("ADMIN", "PROCUREMENT_OFFICER")
                .requestMatchers(HttpMethod.POST, "/api/v1/suppliers/**").hasAnyRole("ADMIN", "PROCUREMENT_OFFICER")
                .requestMatchers(HttpMethod.PUT, "/api/v1/suppliers/**").hasAnyRole("ADMIN", "PROCUREMENT_OFFICER")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/suppliers/**").hasAnyRole("ADMIN", "PROCUREMENT_OFFICER")
                .requestMatchers(HttpMethod.GET, "/api/v1/suppliers/**").hasAnyRole(
                        "ADMIN", "PROCUREMENT_OFFICER", "FINANCE_HEAD", "MANAGER", "DEPARTMENT_HEAD")
                .requestMatchers(HttpMethod.POST, "/api/v1/approval-workflows/**").hasAnyRole("ADMIN", "FINANCE_HEAD")
                .requestMatchers(HttpMethod.PUT, "/api/v1/approval-workflows/**").hasAnyRole("ADMIN", "FINANCE_HEAD")
                .requestMatchers(HttpMethod.PATCH, "/api/v1/approval-workflows/**").hasAnyRole("ADMIN", "FINANCE_HEAD")
                .anyRequest().authenticated())
            .oauth2ResourceServer(o -> o
                .authenticationEntryPoint(errorHandlers)
                .accessDeniedHandler(errorHandlers)
                .jwt(j -> j.jwtAuthenticationConverter(converter)));
        return http.build();
    }

    @Bean
    CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(List.of(allowedOrigins));
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setExposedHeaders(List.of("Content-Disposition"));
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    JwtEncoder jwtEncoder() {
        return new NimbusJwtEncoder(new ImmutableSecret<>(key));
    }

    @Bean
    JwtDecoder jwtDecoder() {
        return NimbusJwtDecoder.withSecretKey(key).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
