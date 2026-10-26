package com.igodating.commons.security;

import com.igodating.commons.security.models.JwtUserWrapper;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public class SecurityRequestModifierImpl implements ConstraintValidator<SecurityRequestModify, SecurityRequestModifier> {

    @Override
    public boolean isValid(SecurityRequestModifier securityRequestModifier, ConstraintValidatorContext constraintValidatorContext) {
        final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        Optional.ofNullable(authentication)
                .map(Authentication::getPrincipal)
                .ifPresent(x -> {
                    // A service calling on behalf of a user carries that user; on its own behalf it carries none.
                    if (x instanceof JwtUserWrapper userWrapper && userWrapper.getJwtUser() != null) {
                        securityRequestModifier.modifyRequest(userWrapper.getJwtUser());
                    }
                });

        return true;
    }
}
