package com.infosys.procurement_system.common;

import com.infosys.procurement_system.user.User;
import com.infosys.procurement_system.user.UserRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;

/** Finds the acting user from the "uid" claim of the validated JWT. Deactivated users are treated as logged out. */
@Component
@RequiredArgsConstructor
public class JwtCurrentUserProvider implements CurrentUserProvider {

    private final UserRepository userRepository;

    @Override
    public Optional<User> findCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof Jwt jwt
                && jwt.getClaim("uid") instanceof Number uid) {
            return userRepository.findById(uid.longValue()).filter(User::isActive);
        }
        return Optional.empty();
    }
}
