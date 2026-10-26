package com.igodating.commons.web.config;

import com.igodating.commons.properties.ApplicationClientsProperties;
import org.springframework.boot.actuate.endpoint.SanitizingFunction;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.DefaultLoginPageConfigurer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

public class ActuatorSecurityConfig {

    private final PasswordEncoder passwordEncoder;
    private final ApplicationClientsProperties applicationClientsProperties;

    public ActuatorSecurityConfig(PasswordEncoder passwordEncoder, ApplicationClientsProperties applicationClientsProperties) {
        this.passwordEncoder = passwordEncoder;
        this.applicationClientsProperties = applicationClientsProperties;

    }

    @Bean
    public SanitizingFunction customSanitizer() {
        return data -> {
            String key = data.getKey().toLowerCase();
            // Добавляем свои ключи для маскировки
            if (key.contains("password") || key.contains("secret") ||
                key.contains("token") || key.contains("key")) {
                return data.withValue("******");
            }
            return data;
        };
    }

    @SuppressWarnings("unchecked")
    @Bean
    @Order(0)
    public SecurityFilterChain actuatorFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher("/actuator/**")
                .authorizeHttpRequests(req -> req.anyRequest().hasAuthority("SYSTEM"))
                .httpBasic(Customizer.withDefaults())
                .logout(AbstractHttpConfigurer::disable)
                .headers(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .anonymous(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .headers(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .authenticationManager(this.actuatorAuthenticationManager(http))
                .removeConfigurer(DefaultLoginPageConfigurer.class);
        return http.build();

    }


    private AuthenticationManager actuatorAuthenticationManager(HttpSecurity http) throws Exception {
        return SwaggerSecurityConfig.swaggerAuthenticationManager(http, applicationClientsProperties, passwordEncoder);
    }
}