package com.igodating.chat.service.service;

import com.igodating.chat.api.ChatType;
import com.igodating.chat.api.request.ChatCreateRequest;
import com.igodating.chat.api.request.CreateMessageRequest;
import com.igodating.chat.api.request.GetChatRequest;
import com.igodating.chat.api.request.GetChatSummaryRequest;
import com.igodating.chat.api.request.GetChatsByPageRequest;
import com.igodating.chat.api.request.GetMessagesByPageRequest;
import com.igodating.chat.api.response.ChatInfoByUserShared;
import com.igodating.chat.api.response.ChatPaginationShared;
import com.igodating.chat.api.response.ChatShared;
import com.igodating.chat.api.response.ChatSummaryResponse;
import com.igodating.chat.api.response.CheckRestrictionsResponse;
import com.igodating.chat.api.response.CheckRestrictionsResponseShared;
import com.igodating.chat.api.response.MessageShared;
import com.igodating.chat.db.api.ChatRepository;
import com.igodating.chat.db.api.dto.ChatDto;
import com.igodating.chat.db.api.dto.ChatInfoByUserDto;
import com.igodating.chat.db.api.dto.ChatMemberCreateDto;
import com.igodating.chat.db.api.dto.ChatPaginationDto;
import com.igodating.chat.db.api.dto.MessageDto;
import com.igodating.chat.service.exception.ChatMemberCreateException;
import com.igodating.chat.service.exception.UserNotAuthorizedException;
import com.igodating.chat.service.mapper.MessageMapper;
import com.igodating.chat.service.service.restrictions.ChatRestrictionsService;
import com.igodating.commons.dto.Page;
import com.igodating.commons.security.models.JwtUser;
import com.igodating.commons.security.models.JwtUserWrapper;
import com.igodating.user.api.connector.UserServiceConnector;
import com.igodating.user.api.dto.UserDto;
import jakarta.persistence.EntityNotFoundException;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Service
@Transactional(readOnly = true)
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Log4j2
public class ChatService {

    private static final Duration USER_SERVICE_TIMEOUT = Duration.ofSeconds(5);

    SimpMessagingTemplate webSocketMessagingTemplate;
    ChatRepository chatPostgresRepository;
    UserServiceConnector userServiceConnector;
    MessageMapper messageMapper;
    ChatCache chatCache;
    int messageLimit;
    ChatRestrictionsService chatRestrictionsService;


    public ChatService(SimpMessagingTemplate webSocketMessagingTemplate,
                       ChatRepository chatPostgresRepository,
                       UserServiceConnector userServiceConnector,
                       MessageMapper messageMapper,
                       ChatCache chatCache,
                       @Value("${default.message-limit:50}") int messageLimit,
                       ChatRestrictionsService chatRestrictionsService) {
        this.webSocketMessagingTemplate = webSocketMessagingTemplate;
        this.chatPostgresRepository = chatPostgresRepository;
        this.userServiceConnector = userServiceConnector;
        this.messageMapper = messageMapper;
        this.chatCache = chatCache;
        this.messageLimit = messageLimit;
        this.chatRestrictionsService = chatRestrictionsService;
    }

    @Transactional
    public Long createChat(ChatCreateRequest request) {
        final Long creatorId = request.getCreatorId();
        if (creatorId == null) {
            throw new UserNotAuthorizedException("A chat is created on behalf of a user");
        }
        final Set<Long> opponentIds = request.getOpponentIdSet().stream()
                .filter(id -> !id.equals(creatorId))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (opponentIds.isEmpty()) {
            throw new ChatMemberCreateException("A chat needs at least one member besides its creator");
        }
        if (request.getType() == ChatType.PRIVATE && opponentIds.size() != 1) {
            throw new ChatMemberCreateException("A private chat is between two users");
        }
        // Two users keep one private conversation instead of starting a new one each time.
        if (request.getType() == ChatType.PRIVATE) {
            final Optional<Long> existingChatId = this.chatPostgresRepository.findPrivateChat(creatorId, opponentIds.iterator().next());
            if (existingChatId.isPresent()) {
                return existingChatId.get();
            }
        }
        final Map<Long, UserDto> users = this.getUsers(Stream.concat(Stream.of(creatorId), opponentIds.stream()).toList());

        final Long chatId = this.chatPostgresRepository.createChat(request);
        final Long chatCreatorId = this.chatPostgresRepository.addChatMember(chatId, this.toChatMember(users.get(creatorId)));
        if (chatCreatorId != null) {
            this.chatPostgresRepository.updateCreator(chatId, chatCreatorId);
        } else {
            log.error("Member with id:{} not added to chat", creatorId);
            throw new ChatMemberCreateException("Member not added");
        }
        this.chatPostgresRepository.addChatMembers(chatId, opponentIds.stream()
                .map(id -> this.toChatMember(users.get(id)))
                .toList());
        return chatId;
    }

    @Transactional
    @PreAuthorize("@securityExpressions.checkUserIsChatMember(#chatId, principal)")
    public MessageShared createMessage(long chatId, CreateMessageRequest request, JwtUserWrapper principal) {
        final JwtUser user = this.extractJwtUser(principal);
        request.setUserId(user.getId());
        // Otherwise messages sent at once all pass the limit check before any of them is written.
        this.chatPostgresRepository.lockChatMember(chatId, user.getId());
        final CheckRestrictionsResponse checkRestrictionsResponse = chatRestrictionsService.check(chatId, request);
        if (checkRestrictionsResponse.isAllCheckPassed()) {
            final MessageDto message = this.chatPostgresRepository.createMessage(chatId, request);
            final MessageShared messageShared = this.messageMapper.mapMessageToShared(message);
            messageShared.setGuid(request.getGuid());
            AfterCommit.run(() -> this.webSocketMessagingTemplate.convertAndSend(ChatWsRoutes.forChat(ChatWsRoutes.CREATE_MESSAGE_EVENT, chatId), messageShared));
            return messageShared;
        } else {
            this.webSocketMessagingTemplate.convertAndSendToUser(user.getUsername(),
                    ChatWsRoutes.forChat(ChatWsRoutes.CHECK_RESTRICTION_MESSAGE_EVENT, chatId),
                    CheckRestrictionsResponseShared.builder()
                            .messages(checkRestrictionsResponse.getMessages())
                            .guid(request.getGuid())
                            .build());
            log.error("Check restrictions is failed. Messages - {}", checkRestrictionsResponse.getMessages());
            return null;
        }
    }

    @PreAuthorize("@securityExpressions.checkUserHasAccessToChat(#chatId, principal)")
    public ChatShared getById(long chatId, GetChatRequest request) {
        final ChatDto chat = this.chatPostgresRepository.getById(chatId, request, this.messageLimit);
        return this.messageMapper.mapChatToShared(chat);
    }

    public Page<ChatPaginationShared> getByPage(GetChatsByPageRequest request) {
        final Page<ChatPaginationDto> chatPage = this.chatPostgresRepository.getByPage(request);
        return chatPage.convertPage(this.messageMapper::mapChatToPaginationShared);
    }

    @PreAuthorize("@securityExpressions.checkUserHasAccessToChat(#request.getChatId(), principal)")
    public Page<MessageShared> getMessagesByPage(GetMessagesByPageRequest request) {
        return this.chatPostgresRepository.getMessagesByPage(request)
                .convertPage(this.messageMapper::mapMessageToShared);
    }

    @Transactional
    @PreAuthorize("@securityExpressions.checkUserHasAccessToChat(#chatId, principal)")
    public boolean addChatMember(long chatId, Collection<Long> userIds) {
        final ChatType chatType = this.chatPostgresRepository.getChatType(chatId)
                .orElseThrow(() -> new EntityNotFoundException("Chat " + chatId + " not found"));
        if (chatType == ChatType.PRIVATE) {
            throw new ChatMemberCreateException("A private chat is between two users, members can't be added to it");
        }
        final Set<Long> newUserIds = userIds.stream()
                .filter(id -> !this.chatCache.getMembersByChat(chatId).contains(id))
                .collect(Collectors.toCollection(LinkedHashSet::new));
        if (newUserIds.isEmpty()) {
            return false;
        }
        final List<ChatMemberCreateDto> members = this.getUsers(newUserIds).values().stream()
                .map(this::toChatMember)
                .toList();
        final boolean success = this.chatPostgresRepository.addChatMembers(chatId, members);
        if (success) {
            chatCache.invalidate(chatId);
            final List<String> userNames = members.stream().map(ChatMemberCreateDto::getUserName).toList();
            AfterCommit.run(() -> webSocketMessagingTemplate.convertAndSend(ChatWsRoutes.forChat(ChatWsRoutes.ADD_MEMBER_TO_CHAT, chatId), userNames));
        }
        return success;
    }

    public Set<Long> getMembersByChatId(long chatId) {
        return this.chatPostgresRepository.getMembersByChatId(chatId);
    }

    @Transactional
    public boolean leaveChat(long chatId, JwtUserWrapper principal) {
        final JwtUser user = this.extractJwtUser(principal);
        final boolean success = this.chatPostgresRepository.leaveChat(chatId, user.getId());
        if (success) {
            chatCache.invalidate(chatId);
            final List<String> userNames = List.of(fullName(user.getFirstName(), user.getSecondName()));
            AfterCommit.run(() -> webSocketMessagingTemplate.convertAndSend(ChatWsRoutes.forChat(ChatWsRoutes.LEAVE_CHAT, chatId), userNames));
        }
        return success;
    }

    public ChatSummaryResponse getChatSummaryByUser(GetChatSummaryRequest request) {
        final Map<Long, ChatInfoByUserShared> chatId2ChatInfo = this.chatPostgresRepository.getChatSummaryByUser(request.getUserId())
                .stream().collect(Collectors.toMap(ChatInfoByUserDto::getId, this.messageMapper::mapToMetaDataShared));
        final Map<ChatType, Long> type2Count = this.chatPostgresRepository.getAllUnreadMessageCountGroupedByChatType(request.getUserId());
        return new ChatSummaryResponse(chatId2ChatInfo, type2Count);
    }

    @PreAuthorize("@securityExpressions.checkUserHasAccessToChat(#chatId, principal)")
    @Transactional
    public boolean readMessages(JwtUserWrapper principal, long chatId, Collection<Long> messageIds) {
        final JwtUser user = this.extractJwtUser(principal);
        return this.chatPostgresRepository.readMessages(chatId, user.getId(), messageIds);
    }

    /**
     * Users as the user service knows them; a chat can't take in someone missing, blocked or deleted there.
     */
    private Map<Long, UserDto> getUsers(Collection<Long> userIds) {
        return Flux.fromIterable(userIds)
                .flatMap(userId -> this.userServiceConnector.getUser(userId)
                        .map(response -> response.orElseThrow(failed -> new ChatMemberCreateException(
                                "User " + userId + " is not available: " + failed.getErrorCode()))))
                .doOnNext(user -> {
                    if (user.isBlocked() || user.getDeletedAt() != null) {
                        throw new ChatMemberCreateException("User " + user.getId() + " is not available");
                    }
                })
                .collectMap(UserDto::getId)
                .timeout(USER_SERVICE_TIMEOUT, Mono.error(() -> new ChatMemberCreateException("User service did not answer in time")))
                .block();
    }

    private ChatMemberCreateDto toChatMember(UserDto user) {
        return new ChatMemberCreateDto(user.getId(), fullName(user.getFirstName(), user.getSecondName()));
    }

    private static String fullName(String firstName, String secondName) {
        return Stream.of(firstName, secondName)
                .filter(StringUtils::hasText)
                .collect(Collectors.joining(" "));
    }

    private JwtUser extractJwtUser(JwtUserWrapper userWrapper) {
        if (userWrapper != null && userWrapper.getJwtUser() != null) {
            return userWrapper.getJwtUser();
        }
        throw new UserNotAuthorizedException("User was not authorized");
    }
}
