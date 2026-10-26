package com.igodating.chat.api.request;

import com.igodating.chat.api.ChatType;
import com.igodating.commons.dto.PaginationRequest;
import com.igodating.commons.security.SecurityRequestModifier;
import com.igodating.commons.security.SecurityRequestModify;
import com.igodating.commons.security.models.JwtUser;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
@SecurityRequestModify
public class GetChatsByPageRequest implements SecurityRequestModifier {

    @NotNull
    @Valid
    private PaginationRequest paginationRequest;
    private ChatType type;
    /**
     * Only chats this user takes part in; a user always sees their own chats only.
     */
    private Long userId;

    @Override
    public void modifyRequest(JwtUser principal) {
        userId = principal.getId();
    }
}
