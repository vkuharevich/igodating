package com.igodating.chat.api.response;

import com.igodating.chat.api.ChatType;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class ChatInfoByUserShared {

    private int unreadMessages;
    private String chatTitle;
    private ChatType chatType;
    private MessageShared lastMessage;
    private List<ChatMemberShared> chatMembers;
}
