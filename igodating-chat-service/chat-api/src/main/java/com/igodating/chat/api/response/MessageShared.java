package com.igodating.chat.api.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.OffsetDateTime;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
@Builder
public class MessageShared {

    private long id;
    private ChatMemberShared creator;
    private String messageText;
    private String guid;
    private OffsetDateTime createdAt;
    private OffsetDateTime updatedAt;
}
