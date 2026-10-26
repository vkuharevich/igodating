package com.igodating.chat.api.request;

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
@SecurityRequestModify
@Builder
public class GetMessagesByPageRequest implements SecurityRequestModifier {

    @NotNull
    @Valid
    private PaginationRequest paginationRequest;
    private long chatId;
    private Long userId;

    @Override
    public void modifyRequest(JwtUser principal) {
        userId = principal.getId();
    }
}
