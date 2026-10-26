package com.igodating.chat.service.service;

public interface ChatWsRoutes {
    String APPLICATION_PREFIX = "/app";
    String APPLICATION_DESTINATIONS = APPLICATION_PREFIX + "/**";
    String CHAT_ID_VARIABLE = "chatId";
    String CHAT_TOPICS = "/topic/chats/{" + CHAT_ID_VARIABLE + ":\\d+}/**";
    String USER_QUEUES = "/user/queue/**";

    String CREATE_MESSAGE = "chats/{chat_id}/message/create";
    String CREATE_MESSAGE_EVENT = "/topic/chats/{chat_id}/message/create/event";
    String LEAVE_CHAT = "/topic/chats/{chat_id}/member/leave/event";
    String ADD_MEMBER_TO_CHAT = "/topic/chats/{chat_id}/member/add/event";
    String READ_MESSAGES = "chats/{chat_id}/message/read";
    /**
     * Sent only to the author whose message broke a chat restriction; the client subscribes with the "/user" prefix.
     */
    String CHECK_RESTRICTION_MESSAGE_EVENT = "/queue/chats/{chat_id}/message/create/check-restrictions/event";
    /**
     * Why the sender's last websocket message failed; the client subscribes with the "/user" prefix.
     */
    String ERRORS = "/queue/errors";

    static String forChat(String destination, long chatId) {
        return destination.replace("{chat_id}", String.valueOf(chatId));
    }
}
