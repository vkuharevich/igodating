package com.igodating.user.api.connector;

import com.igodating.commons.connector.BaseConnector;
import com.igodating.commons.connector.RequestWrapper;
import com.igodating.commons.dto.ResponseWrapper;
import com.igodating.user.api.UserRoutes;
import com.igodating.user.api.dto.UserDto;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

public class UserServiceConnector extends BaseConnector {

    public UserServiceConnector(WebClient webClient, JsonMapper mapper) {
        this(webClient, UserRoutes.DEFAULT_URL, mapper);
    }

    public UserServiceConnector(WebClient webClient, String baseUrl, JsonMapper mapper) {
        super(webClient, baseUrl, mapper);
    }

    public Mono<ResponseWrapper<UserDto>> getUser(Long userId) {
        return this.getAction(UserRoutes.USER_BY_ID, new TypeReference<>() {
        }, RequestWrapper.empty(), userId);
    }
}
