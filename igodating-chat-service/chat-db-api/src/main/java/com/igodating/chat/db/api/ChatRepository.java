package com.igodating.chat.db.api;

import com.igodating.chat.api.ChatType;
import com.igodating.chat.api.request.ChatCreateRequest;
import com.igodating.chat.api.request.CreateMessageRequest;
import com.igodating.chat.api.request.GetChatRequest;
import com.igodating.chat.api.request.GetChatsByPageRequest;
import com.igodating.chat.api.request.GetMessagesByPageRequest;
import com.igodating.chat.db.api.dto.ChatDto;
import com.igodating.chat.db.api.dto.ChatInfoByUserDto;
import com.igodating.chat.db.api.dto.ChatMemberCreateDto;
import com.igodating.chat.db.api.dto.ChatPaginationDto;
import com.igodating.chat.db.api.dto.MessageDto;
import com.igodating.commons.dto.Page;

import java.time.Duration;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public interface ChatRepository {

    Long createChat(ChatCreateRequest request);

    boolean updateCreator(long chatId, long chatMemberId);

    Optional<ChatType> getChatType(long chatId);

    /**
     * The private chat both users are still in, if they already have one.
     */
    Optional<Long> findPrivateChat(long userId, long opponentId);

    ChatDto getById(long chatId, GetChatRequest request, long messageLimit);

    Page<ChatPaginationDto> getByPage(GetChatsByPageRequest request);

    MessageDto createMessage(long chatId, CreateMessageRequest request);

    Page<MessageDto> getMessagesByPage(GetMessagesByPageRequest request);

    Long addChatMember(long chatId, ChatMemberCreateDto dto);

    boolean addChatMembers(long chatId, Collection<ChatMemberCreateDto> createDtoList);

    /**
     * Ids of the users currently in the chat, without those who left it or were removed.
     */
    Set<Long> getMembersByChatId(long chatId);

    boolean leaveChat(long chatId, long userId);

    /**
     * Holds the member until the transaction ends, so one member's messages are checked and written one at a time.
     */
    void lockChatMember(long chatId, long userId);

    List<ChatInfoByUserDto> getChatSummaryByUser(Long userId);

    Map<ChatType, Long> getAllUnreadMessageCountGroupedByChatType(Long userId);

    boolean readMessages(long chatId, long userId, Collection<Long> messageIds);

    int getCountMessageByDuration(Duration duration, long chatId, long userId);

    Set<ChatRestrictionDto> getChatRestrictions();
}
