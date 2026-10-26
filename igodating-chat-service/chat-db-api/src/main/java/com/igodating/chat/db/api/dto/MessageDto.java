package com.igodating.chat.db.api.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@Builder
@AllArgsConstructor
public class MessageDto {

    private long id;
    private ChatMemberDto creator;
    private String messageText;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
