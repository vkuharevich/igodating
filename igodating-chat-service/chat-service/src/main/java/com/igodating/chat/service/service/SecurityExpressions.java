package com.igodating.chat.service.service;

import com.igodating.commons.security.models.JwtUser;
import com.igodating.commons.security.models.JwtUserWrapper;
import com.igodating.commons.security.models.Role;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class SecurityExpressions {

    private final ChatCache chatCache;

    /**
     * A user reaches only the chats they are in, an admin reaches every chat,
     * and a service calling on its own behalf is trusted.
     */
    public boolean checkUserHasAccessToChat(long chatId, Object principal) {
        if (principal instanceof JwtUserWrapper principalWrapper) {
            final JwtUser jwtUser = principalWrapper.getJwtUser();
            if (jwtUser == null) return principalWrapper.isBackendWrapper();
            if (jwtUser.hasRole(Role.ADMIN)) return true;
            return chatCache.getMembersByChat(chatId).contains(jwtUser.getId());
        }
        return false;
    }

    /**
     * Only someone in the chat may speak in it; an admin may read any chat but not write to it.
     */
    public boolean checkUserIsChatMember(long chatId, Object principal) {
        if (principal instanceof JwtUserWrapper principalWrapper && principalWrapper.getJwtUser() != null) {
            return chatCache.getMembersByChat(chatId).contains(principalWrapper.getJwtUser().getId());
        }
        return false;
    }
}
