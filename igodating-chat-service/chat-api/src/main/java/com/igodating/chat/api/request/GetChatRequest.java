package com.igodating.chat.api.request;

import com.igodating.commons.security.SecurityRequestModifier;
import com.igodating.commons.security.SecurityRequestModify;
import com.igodating.commons.security.models.JwtUser;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@SecurityRequestModify
@Builder
public class GetChatRequest implements SecurityRequestModifier {

    /**
     * The reader: which messages are still unread is counted for this user.
     */
    private Long userId;

    @Override
    public void modifyRequest(JwtUser principal) {
        userId = principal.getId();
    }
}
