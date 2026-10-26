package com.igodating.chat.api.request;

import com.igodating.commons.security.SecurityRequestModifier;
import com.igodating.commons.security.SecurityRequestModify;
import com.igodating.commons.security.models.JwtUser;
import jakarta.validation.constraints.Min;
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
public class GetChatSummaryRequest implements SecurityRequestModifier {

    @Min(1)
    private Long userId;

    @Override
    public void modifyRequest(JwtUser principal) {
        this.userId = principal.getId();
    }
}
