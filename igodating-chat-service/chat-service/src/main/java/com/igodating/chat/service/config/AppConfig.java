package com.igodating.chat.service.config;

import com.igodating.commons.config.ExceptionDetailsConfiguration;
import com.igodating.commons.security.BackendHeaderThreadLocalServletExchangeFilterFunction;
import com.igodating.user.api.connector.UserServiceConnector;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.MessageSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.context.support.MessageSourceAccessor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.codec.json.JacksonJsonDecoder;
import org.springframework.http.codec.json.JacksonJsonEncoder;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.util.unit.DataSize;
import org.springframework.web.reactive.function.client.WebClient;
import tools.jackson.databind.json.JsonMapper;

@Configuration
@EnableScheduling
@EnableMethodSecurity
@Import(ExceptionDetailsConfiguration.class)
public class AppConfig {

    @Bean
    public WebClient webClient(BackendHeaderThreadLocalServletExchangeFilterFunction backendHeaderFilterFunction,
                               JsonMapper mapper) {
        return WebClient.builder()
                .filter(backendHeaderFilterFunction)
                .codecs(clientCodecConfigurer -> {
                    clientCodecConfigurer.defaultCodecs().maxInMemorySize(Math.toIntExact(DataSize.ofMegabytes(2).toBytes()));
                    clientCodecConfigurer.defaultCodecs().jacksonJsonDecoder(new JacksonJsonDecoder(mapper));
                    clientCodecConfigurer.defaultCodecs().jacksonJsonEncoder(new JacksonJsonEncoder(mapper));
                })
                .defaultHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    @Bean
    public UserServiceConnector userServiceConnector(WebClient webClient, JsonMapper mapper,
                                                     @Value("${igodating.services.user-service-url}") String userServiceUrl) {
        return new UserServiceConnector(webClient, userServiceUrl, mapper);
    }

    @Bean
    public MessageSourceAccessor messageSourceAccessor(MessageSource messageSource) {
        return new MessageSourceAccessor(messageSource);
    }
}
