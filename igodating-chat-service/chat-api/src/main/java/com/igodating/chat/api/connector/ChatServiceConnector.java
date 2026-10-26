package com.igodating.chat.api.connector;

import com.igodating.chat.api.ChatRoutes;
import com.igodating.chat.api.request.ChatCreateRequest;
import com.igodating.chat.api.request.GetChatRequest;
import com.igodating.chat.api.request.GetChatSummaryRequest;
import com.igodating.chat.api.request.GetChatsByPageRequest;
import com.igodating.chat.api.request.GetMessagesByPageRequest;
import com.igodating.chat.api.response.ChatPaginationShared;
import com.igodating.chat.api.response.ChatShared;
import com.igodating.chat.api.response.ChatSummaryResponse;
import com.igodating.chat.api.response.MessageShared;
import com.igodating.commons.connector.BaseConnector;
import com.igodating.commons.connector.RequestWrapper;
import com.igodating.commons.dto.Page;
import com.igodating.commons.dto.ResponseWrapper;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

public class ChatServiceConnector extends BaseConnector {

    public ChatServiceConnector(WebClient webClient, JsonMapper mapper) {
        this(webClient, ChatRoutes.DEFAULT_URL, mapper);
    }

    public ChatServiceConnector(WebClient webClient, String baseUrl, JsonMapper mapper) {
        super(webClient, baseUrl, mapper);
    }

    public Mono<ResponseWrapper<Long>> createChat(ChatCreateRequest request) {
        return this.postAction(ChatRoutes.External.CHATS, Long.class, RequestWrapper.builder()
                .requestBody(request)
                .build());
    }

    public Mono<ResponseWrapper<ChatShared>> getChatById(long chatId, GetChatRequest request) {
        return this.getAction(ChatRoutes.External.CHAT_BY_ID, new TypeReference<>() {
        }, RequestWrapper.builder().requestParamsObject(request).build(), chatId);
    }

    public Mono<ResponseWrapper<Page<ChatPaginationShared>>> getChatByPage(GetChatsByPageRequest request) {
        return this.getAction(ChatRoutes.External.CHATS, new TypeReference<>() {
                },
                RequestWrapper.builder().requestParamsObject(request).build());
    }

    public Mono<ResponseWrapper<Page<MessageShared>>> getMessageByPage(GetMessagesByPageRequest request) {
        return this.getAction(ChatRoutes.External.CHAT_MESSAGES, new TypeReference<>() {
                },
                RequestWrapper.builder().requestParamsObject(request).build(), request.getChatId());
    }

    public Mono<ResponseWrapper<Boolean>> leaveChat(long chatId) {
        return this.deleteAction(ChatRoutes.External.LEAVE_CHAT, Boolean.class,
                RequestWrapper.empty(), chatId);
    }

    public Mono<ResponseWrapper<Boolean>> addChatMembers(long chatId, List<Long> userIds) {
        return this.postAction(ChatRoutes.External.CHAT_MEMBERS, Boolean.class,
                RequestWrapper.builder().requestBody(userIds).build(), chatId);
    }

    public Mono<ResponseWrapper<ChatSummaryResponse>> getChatSummaryByUser(GetChatSummaryRequest request) {
        return this.getAction(ChatRoutes.External.CHAT_SUMMARY, new TypeReference<>() {
                },
                RequestWrapper.builder().requestParamsObject(request).build());
    }
}
