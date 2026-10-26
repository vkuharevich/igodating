package com.igodating.chat.service.config.interceptor;

import com.igodating.commons.security.JwtConstants;
import com.igodating.commons.security.models.JwtAuthenticationToken;
import com.igodating.commons.security.models.JwtUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.util.StringUtils;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.SecretKey;

/**
 * Authenticates a STOMP session by the user token sent with CONNECT.
 */
@RequiredArgsConstructor
public class JwtUserAuthenticationInterceptor implements ChannelInterceptor {

    private final SecretKey secretKey;
    private final JsonMapper mapper;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            final String header = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
            if (!StringUtils.startsWithIgnoreCase(header, "bearer ")) {
                return message;
            }
            final String tokenValue = header.substring(7);
            final Claims claims = Jwts.parser()
                    .verifyWith(this.secretKey)
                    .clockSkewSeconds(45L)
                    .build()
                    .parseSignedClaims(tokenValue)
                    .getPayload();
            final JwtUser user = this.mapper.readValue(claims.get(JwtConstants.USER, String.class), JwtUser.class);
            if (user.isBlocked()) {
                return message;
            }
            final JwtAuthenticationToken authentication = new JwtAuthenticationToken(user, user.getAuthorities());
            accessor.setUser(authentication);
        }
        return message;
    }
}
