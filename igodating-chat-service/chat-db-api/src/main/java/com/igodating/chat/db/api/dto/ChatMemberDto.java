package com.igodating.chat.db.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@Builder
public class ChatMemberDto {

    private long id;
    private long userId;
    private String fullName;
    private boolean kicked;
    private long chatId;
}
