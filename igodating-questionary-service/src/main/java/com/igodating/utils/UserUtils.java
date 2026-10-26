package com.igodating.utils;

import com.igodating.commons.security.models.JwtUserWrapper;
import lombok.experimental.UtilityClass;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

@UtilityClass
public class UserUtils {

    /**
     * The user the request is made by, directly or through another service acting on their behalf.
     */
    public static Long getCurrentUserId() {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof JwtUserWrapper userWrapper
                && userWrapper.getJwtUser() != null) {
            return userWrapper.getJwtUser().getId();
        }
        throw new AuthenticationCredentialsNotFoundException("Questionaries belong to users, but the request carries none");
    }
}
