package com.igodating.chat.service.config.interceptor;

import com.igodating.commons.exception.ApiErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Lazy;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * Tells the client its message was refused and ends the session; otherwise it would wait for an answer forever.
 * UNAUTHORIZED means the user has to log in again, ACCESS_DENIED that this user may not do it.
 * Must be the first interceptor of the channel to learn about refusals of all the others.
 */
@Component
public class RefusalInterceptor implements ChannelInterceptor {

    private final MessageChannel clientOutboundChannel;

    public RefusalInterceptor(@Lazy @Qualifier("clientOutboundChannel") MessageChannel clientOutboundChannel) {
        this.clientOutboundChannel = clientOutboundChannel;
    }

    @Override
    public void afterSendCompletion(Message<?> message, MessageChannel channel, boolean sent, Exception ex) {
        final SimpMessageType type = SimpMessageHeaderAccessor.getMessageType(message.getHeaders());
        if (ex == null || type == SimpMessageType.DISCONNECT) {
            return;
        }
        final boolean loggedIn = type != SimpMessageType.CONNECT && SimpMessageHeaderAccessor.getUser(message.getHeaders()) != null;
        final StompHeaderAccessor error = StompHeaderAccessor.create(StompCommand.ERROR);
        error.setSessionId(SimpMessageHeaderAccessor.getSessionId(message.getHeaders()));
        error.setMessage((loggedIn ? ApiErrorCode.ACCESS_DENIED : ApiErrorCode.UNAUTHORIZED).name());
        this.clientOutboundChannel.send(MessageBuilder.createMessage(new byte[0], error.getMessageHeaders()));
    }
}
