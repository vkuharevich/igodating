package com.igodating.chat.service.config;

import com.igodating.chat.api.ChatRoutes;
import com.igodating.chat.service.service.ChatWsRoutes;
import com.igodating.chat.service.service.SecurityExpressions;
import com.igodating.commons.properties.ApplicationClientsProperties;
import com.igodating.commons.security.Http401AuthenticationEntryPoint;
import com.igodating.commons.security.JwtSecurityConfiguration;
import com.igodating.commons.security.NoOpAuthenticationManager;
import com.igodating.commons.security.filters.JwtBackendAuthenticationFilter;
import com.igodating.commons.security.filters.JwtUserAuthenticationFilter;
import com.igodating.commons.web.config.ActuatorSecurityConfig;
import com.igodating.commons.web.config.SwaggerSecurityConfig;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.SimpMessageType;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.messaging.access.intercept.MessageMatcherDelegatingAuthorizationManager;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(ApplicationClientsProperties.class)
@Import({JwtSecurityConfiguration.class, ActuatorSecurityConfig.class, SwaggerSecurityConfig.class})
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   WebProperties webProperties,
                                                   JwtUserAuthenticationFilter jwtUserAuthenticationFilter,
                                                   JwtBackendAuthenticationFilter jwtBackendAuthenticationFilter) throws Exception {
        // The websocket handshake stays open: a browser cannot send a token with it, so the STOMP CONNECT carries it.
        // The API takes tokens only: a basic-auth client is no user, so it would see every chat.
        http.authorizeHttpRequests(req -> req
                        .requestMatchers(webProperties.getError().getPath()).permitAll()
                        .requestMatchers(ChatRoutes.ROOT + "/**").authenticated()
                        .anyRequest().permitAll())
                .headers(AbstractHttpConfigurer::disable)
                .sessionManagement(x -> x.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .logout(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(x -> x.authenticationEntryPoint(new Http401AuthenticationEntryPoint()))
                .addFilterAt(jwtUserAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtBackendAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .authenticationManager(new NoOpAuthenticationManager());
        return http.build();
    }

    /**
     * Only chat members may listen to a chat, and clients may send only to the application, never straight to a topic.
     */
    @Bean
    public AuthorizationManager<Message<?>> messageAuthorizationManager(SecurityExpressions securityExpressions) {
        return MessageMatcherDelegatingAuthorizationManager.builder()
                .simpTypeMatchers(SimpMessageType.DISCONNECT).permitAll()
                .nullDestMatcher().authenticated()
                .simpSubscribeDestMatchers(ChatWsRoutes.CHAT_TOPICS).access((authentication, context) -> {
                    final Authentication user = authentication.get();
                    final long chatId = Long.parseLong(context.getVariables().get(ChatWsRoutes.CHAT_ID_VARIABLE));
                    return new AuthorizationDecision(user != null && user.isAuthenticated()
                            && securityExpressions.checkUserHasAccessToChat(chatId, user.getPrincipal()));
                })
                .simpSubscribeDestMatchers(ChatWsRoutes.USER_QUEUES).authenticated()
                .simpMessageDestMatchers(ChatWsRoutes.APPLICATION_DESTINATIONS).authenticated()
                .anyMessage().denyAll()
                .build();
    }
}
