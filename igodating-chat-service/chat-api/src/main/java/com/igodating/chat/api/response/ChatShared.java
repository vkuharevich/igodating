package com.igodating.chat.api.response;

import com.igodating.chat.api.ChatType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class ChatShared {

    private long id;
    private String title;
    private ChatType type;
    private List<MessageShared> messages;
    private List<MessageShared> unreadMessages;
}
