package com.igodating.chat.service.controller;

import com.igodating.chat.api.ChatRoutes;
import com.igodating.chat.api.request.ChatCreateRequest;
import com.igodating.chat.api.request.CreateMessageRequest;
import com.igodating.chat.api.request.GetChatRequest;
import com.igodating.chat.api.request.GetChatSummaryRequest;
import com.igodating.chat.api.request.GetChatsByPageRequest;
import com.igodating.chat.api.request.GetMessagesByPageRequest;
import com.igodating.chat.api.response.ChatPaginationShared;
import com.igodating.chat.api.response.ChatShared;
import com.igodating.chat.api.response.ChatSummaryResponse;
import com.igodating.chat.api.response.MessageShared;
import com.igodating.chat.service.exception.ChatMemberCreateException;
import com.igodating.chat.service.exception.UserNotAuthorizedException;
import com.igodating.chat.service.service.ChatService;
import com.igodating.chat.service.service.ChatWsRoutes;
import com.igodating.commons.dto.Page;
import com.igodating.commons.dto.ResponseWrapper;
import com.igodating.commons.exception.ApiErrorCode;
import com.igodating.commons.security.models.JwtUserWrapper;
import com.igodating.commons.utils.ExceptionToStringConverter;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Min;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.log4j.Log4j2;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.messaging.handler.annotation.DestinationVariable;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Tag(description = "Chat service API", name = "Chat service")
@Log4j2
public class ChatController {
    ChatService chatService;
    ExceptionToStringConverter exceptionToStringConverter;

    public ChatController(ChatService chatService, ExceptionToStringConverter exceptionToStringConverter) {
        this.chatService = chatService;
        this.exceptionToStringConverter = exceptionToStringConverter;
    }

    @MessageExceptionHandler
    @SendToUser(destinations = ChatWsRoutes.ERRORS, broadcast = false)
    public ResponseWrapper<Void> handleMessageException(Exception e) {
        log.error("Error while handling a chat websocket message", e);
        return switch (e) {
            case AccessDeniedException accessDenied -> ResponseWrapper.fail(ApiErrorCode.ACCESS_DENIED, accessDenied.getMessage());
            case ChatMemberCreateException memberCreate -> ResponseWrapper.fail(ApiErrorCode.CHAT_MEMBER_CREATE, memberCreate.getMessage());
            case UserNotAuthorizedException notAuthorized -> ResponseWrapper.fail(ApiErrorCode.UNAUTHORIZED, notAuthorized.getMessage());
            case MethodArgumentNotValidException notValid -> ResponseWrapper.fail(ApiErrorCode.INVALID_FORM_PARAM, notValid.getMessage());
            default -> ResponseWrapper.fail(ApiErrorCode.INTERNAL_SERVER_ERROR, this.exceptionToStringConverter.convert(e));
        };
    }

    @Operation(summary = "Create chat", description = "Create chat by request. The current user becomes its creator")
    @PostMapping(ChatRoutes.External.CHATS)
    public ResponseWrapper<Long> createChat(@RequestBody @Validated ChatCreateRequest request) {
        return ResponseWrapper.ok(this.chatService.createChat(request));
    }

    @Operation(summary = "get chat by page", description = "get chats of the current user by page")
    @GetMapping(ChatRoutes.External.CHATS)
    public ResponseWrapper<Page<ChatPaginationShared>> getByPage(@ParameterObject @Validated GetChatsByPageRequest request) {
        return ResponseWrapper.ok(this.chatService.getByPage(request));
    }

    @Operation(summary = "get chat by id", description = "get chat by id")
    @GetMapping(ChatRoutes.External.CHAT_BY_ID)
    public ResponseWrapper<ChatShared> getById(@PathVariable("id") long chatId, @ParameterObject @Validated GetChatRequest request) {
        return ResponseWrapper.ok(this.chatService.getById(chatId, request));
    }

    @Operation(summary = "leave chat", description = "Leave chat. User should be authorized")
    @DeleteMapping(ChatRoutes.External.LEAVE_CHAT)
    public ResponseWrapper<Boolean> leaveChat(@AuthenticationPrincipal JwtUserWrapper principal,
                                              @PathVariable("id") long chatId) {
        return ResponseWrapper.ok(this.chatService.leaveChat(chatId, principal));
    }

    @Operation(summary = "Add chat members", description = "Add users to a group chat by their ids")
    @PostMapping(ChatRoutes.External.CHAT_MEMBERS)
    public ResponseWrapper<Boolean> addChatMember(@PathVariable("id") long chatId, @RequestBody List<Long> userIds) {
        return ResponseWrapper.ok(this.chatService.addChatMember(chatId, userIds));
    }

    @MessageMapping(ChatWsRoutes.CREATE_MESSAGE)
    public void createMessage(@DestinationVariable("chat_id") @Min(1) long chatId,
                              @Payload @Validated CreateMessageRequest request,
                              @AuthenticationPrincipal JwtUserWrapper principal) {
        this.chatService.createMessage(chatId, request, principal);
    }

    @Operation(summary = "Get messages", description = "Get messages by page")
    @GetMapping(ChatRoutes.External.CHAT_MESSAGES)
    public ResponseWrapper<Page<MessageShared>> getMessagesByPage(@PathVariable("id") long chatId,
                                                                  @ParameterObject @Validated GetMessagesByPageRequest request) {
        request.setChatId(chatId);
        return ResponseWrapper.ok(this.chatService.getMessagesByPage(request));
    }

    @MessageMapping(ChatWsRoutes.READ_MESSAGES)
    public void readMessages(@DestinationVariable("chat_id") @Min(1) long chatId,
                             @AuthenticationPrincipal JwtUserWrapper principal,
                             @Payload List<Long> messageIds) {
        this.chatService.readMessages(principal, chatId, messageIds);
    }

    @Operation(summary = "Get summary by chats",
            description = """
                    Get summary response by chat which contains info about
                    unread messages and meta info about chat. Response is map where key is chat id""")
    @GetMapping(ChatRoutes.External.CHAT_SUMMARY)
    public ResponseWrapper<ChatSummaryResponse> chatSummaryByUser(@ParameterObject @Validated GetChatSummaryRequest request) {
        return ResponseWrapper.ok(this.chatService.getChatSummaryByUser(request));
    }
}
