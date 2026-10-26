package com.igodating.chat.api.request;

import com.igodating.commons.security.SecurityRequestModifier;
import com.igodating.commons.security.SecurityRequestModify;
import com.igodating.commons.security.models.JwtUser;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@SecurityRequestModify
public class CreateMessageRequest implements SecurityRequestModifier {

    /**
     * Client-side id of the message, echoed back so the sender can match the reply to what it sent.
     */
    private String guid;
    @NotBlank
    private String messageText;
    private Long userId;

    @Override
    public void modifyRequest(JwtUser principal) {
        userId = principal.getId();
    }
}
