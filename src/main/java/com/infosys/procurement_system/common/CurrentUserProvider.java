package com.infosys.procurement_system.common;

import com.infosys.procurement_system.common.exception.ForbiddenOperationException;
import com.infosys.procurement_system.user.User;
import java.util.Optional;

/**
 * Answers "who is the user making this request?".
 * The answer comes from the logged-in user's JWT (see JwtCurrentUserProvider), so no service code needs to know how.
 */
public interface CurrentUserProvider {

    Optional<User> findCurrentUser();

    default User requireCurrentUser() {
        return findCurrentUser().orElseThrow(() -> new ForbiddenOperationException(
                "No logged-in user. Log in at POST /api/v1/auth/login and send the token as a Bearer token."));
    }
}
