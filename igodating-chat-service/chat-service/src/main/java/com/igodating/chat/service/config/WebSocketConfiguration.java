package com.igodating.chat.service.config;

import com.igodating.chat.api.ChatRoutes;
import com.igodating.chat.service.config.interceptor.ChatTopicOutboundInterceptor;
import com.igodating.chat.service.config.interceptor.CustomHandshakeHandler;
import com.igodating.chat.service.config.interceptor.JwtUserAuthenticationInterceptor;
import com.igodating.chat.service.config.interceptor.RefusalInterceptor;
import com.igodating.chat.service.service.ChatWsRoutes;
import com.igodating.commons.security.JwtSecurityProperties;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.Message;
import org.springframework.messaging.handler.invocation.HandlerMethodArgumentResolver;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.security.authorization.AuthorizationEventPublisher;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.authorization.SpringAuthorizationEventPublisher;
import org.springframework.security.messaging.access.intercept.AuthorizationChannelInterceptor;
import org.springframework.security.messaging.context.AuthenticationPrincipalArgumentResolver;
import org.springframework.security.messaging.context.SecurityContextChannelInterceptor;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.server.standard.StandardWebSocketUpgradeStrategy;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;

@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfiguration implements WebSocketMessageBrokerConfigurer {

    private final ApplicationContext context;

    public WebSocketConfiguration(ApplicationContext context) {
        this.context = context;
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry config) {
        config.enableSimpleBroker("/topic", "/queue");
        config.setApplicationDestinationPrefixes(ChatWsRoutes.APPLICATION_PREFIX);
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> argumentResolvers) {
        argumentResolvers.add(new AuthenticationPrincipalArgumentResolver());
    }

    @Override
    @SuppressWarnings("unchecked")
    public void configureClientInboundChannel(ChannelRegistration registration) {
        final AuthorizationManager<Message<?>> messageAuthorizationManager = context.getBean("messageAuthorizationManager", AuthorizationManager.class);
        AuthorizationChannelInterceptor authz = new AuthorizationChannelInterceptor(messageAuthorizationManager);
        AuthorizationEventPublisher publisher = new SpringAuthorizationEventPublisher(this.context);
        authz.setAuthorizationEventPublisher(publisher);
        final JwtUserAuthenticationInterceptor jwtUserAuthenticationInterceptor = context.getBean(JwtUserAuthenticationInterceptor.class);
        registration.interceptors(context.getBean(RefusalInterceptor.class), jwtUserAuthenticationInterceptor, new SecurityContextChannelInterceptor(), authz);
    }

    @Override
    public void configureClientOutboundChannel(ChannelRegistration registration) {
        registration.interceptors(context.getBean(ChatTopicOutboundInterceptor.class));
    }


    @Bean
    public JwtUserAuthenticationInterceptor jwtUserAuthenticationInterceptor(JsonMapper mapper, JwtSecurityProperties jwtSecurityProperties) {
        return new JwtUserAuthenticationInterceptor(jwtSecurityProperties.userTokenKey(), mapper);
    }

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // Messages a user sends land in the chat in the order they were sent.
        registry.setPreserveReceiveOrder(true);
        registry.addEndpoint(ChatRoutes.WS_REGISTRY)
                .setAllowedOrigins("*")
                .setHandshakeHandler(new CustomHandshakeHandler(new StandardWebSocketUpgradeStrategy()));
    }
}
