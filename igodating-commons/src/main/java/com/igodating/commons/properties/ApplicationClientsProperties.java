package com.igodating.commons.properties;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.util.ArrayList;
import java.util.List;

@Data
@Component
@ConfigurationProperties(prefix = "app-clients")
@Validated
public class ApplicationClientsProperties {
    @Valid
    private List<ApplicationClient> clients = new ArrayList<>();

    @Data
    public static class ApplicationClient {
        @NotEmpty
        private String username;
        @NotEmpty
        @ToString.Exclude
        private String password;
        @NotEmpty
        private String[] authorities;
    }

}
