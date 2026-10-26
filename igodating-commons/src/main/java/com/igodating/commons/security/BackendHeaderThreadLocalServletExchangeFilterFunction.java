package com.igodating.commons.security;

import com.igodating.commons.security.models.JwtUser;
import com.igodating.commons.security.models.JwtUserWrapper;
import io.jsonwebtoken.JwtBuilder;
import io.jsonwebtoken.Jwts;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFilterFunction;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.SecretKey;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;

public class BackendHeaderThreadLocalServletExchangeFilterFunction implements ExchangeFilterFunction {

    // A backend token only has to survive a single call, so a leaked one is soon useless.
    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(1);

    private final JsonMapper jsonMapper;
    private final String appName;
    private final SecretKey secretKey;

    public BackendHeaderThreadLocalServletExchangeFilterFunction(JsonMapper jsonMapper, String appName, SecretKey secretKey) {
        this.jsonMapper = jsonMapper;
        this.appName = appName;
        this.secretKey = secretKey;
    }

    @Override
    public Mono<ClientResponse> filter(ClientRequest clientRequest, ExchangeFunction nextFilter) {

        return Mono.deferContextual(contextView -> {
            final JwtUserWrapper userWrapper;
            final Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.getPrincipal() instanceof JwtUserWrapper principal) {
                userWrapper = principal;
            } else {
                userWrapper = contextView.getOrDefault(JwtUserWrapper.class, null);
            }
            final JwtUser user = userWrapper != null ? userWrapper.getJwtUser() : null;
            final Instant now = Instant.now();
            final JwtBuilder jwtBuilder = Jwts.builder()
                    .issuer(appName)
                    .issuedAt(Date.from(now))
                    .expiration(Date.from(now.plus(TOKEN_LIFETIME)))
                    .claim(JwtConstants.AUTHORITIES, JwtConstants.BACKEND_AUTHORITY);
            if (user != null) {
                jwtBuilder.claim(JwtConstants.USER, jsonMapper.writeValueAsString(user));
            }
            final String token = "Bearer " + jwtBuilder.signWith(secretKey).compact();
            return nextFilter.exchange(ClientRequest.from(clientRequest)
                    .headers(httpHeaders -> httpHeaders.set(JwtConstants.HEADER_BACKEND_AUTHORIZATION, token))
                    .build());
        });
    }
}
