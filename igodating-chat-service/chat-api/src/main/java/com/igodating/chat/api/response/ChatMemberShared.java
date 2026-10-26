package com.igodating.chat.api.response;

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
public class ChatMemberShared {

    private long id;
    private long userId;
    private String fullName;
    /**
     * The user has left the chat or was removed from it.
     */
    private boolean kicked;
    private long chatId;
}
