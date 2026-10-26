package com.igodating.chat.service.config.interceptor;

import com.igodating.chat.service.service.SecurityExpressions;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageHeaders;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

import java.security.Principal;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Delivers a chat's events only to people still allowed into it:
 * someone who left stops receiving the chat even on a subscription made before.
 */
@Component
@RequiredArgsConstructor
public class ChatTopicOutboundInterceptor implements ChannelInterceptor {

    private static final Pattern CHAT_TOPIC = Pattern.compile("^/topic/chats/(\\d+)/");

    private final SecurityExpressions securityExpressions;
    private final Map<String, Principal> sessionId2User = new ConcurrentHashMap<>();

    @EventListener
    public void onConnected(SessionConnectedEvent event) {
        final String sessionId = SimpMessageHeaderAccessor.getSessionId(event.getMessage().getHeaders());
        if (sessionId != null && event.getUser() != null) {
            sessionId2User.put(sessionId, event.getUser());
        }
    }

    @EventListener
    public void onDisconnected(SessionDisconnectEvent event) {
        sessionId2User.remove(event.getSessionId());
    }

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        final MessageHeaders headers = message.getHeaders();
        if (SimpMessageHeaderAccessor.getMessageType(headers) != SimpMessageType.MESSAGE) {
            return message;
        }
        final String destination = SimpMessageHeaderAccessor.getDestination(headers);
        final Matcher chatTopic = destination != null ? CHAT_TOPIC.matcher(destination) : null;
        if (chatTopic == null || !chatTopic.find()) {
            return message;
        }
        final String sessionId = SimpMessageHeaderAccessor.getSessionId(headers);
        final Principal user = sessionId != null ? sessionId2User.get(sessionId) : null;
        final boolean allowed = user instanceof Authentication authentication
                && securityExpressions.checkUserHasAccessToChat(Long.parseLong(chatTopic.group(1)), authentication.getPrincipal());
        return allowed ? message : null;
    }
}
