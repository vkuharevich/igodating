package com.igodating.chat.db.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.Setter;

@Builder
@Getter
@Setter
@AllArgsConstructor
@EqualsAndHashCode
public class ChatMemberCreateDto {

    private long userId;
    /**
     * The user's name as the user service had it when the user joined the chat.
     */
    private String userName;
}
