package com.igodating.commons.web.config;

import com.igodating.commons.properties.ApplicationClientsProperties;
import org.springdoc.core.utils.Constants;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.builders.AuthenticationManagerBuilder;
import org.springframework.security.config.annotation.authentication.configurers.provisioning.InMemoryUserDetailsManagerConfigurer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.DefaultLoginPageConfigurer;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;


@ConditionalOnProperty(value = Constants.SPRINGDOC_ENABLED, havingValue = "true")
public class SwaggerSecurityConfig {

    public static final String[] SWAGGER_AUTH_LIST = {
            // -- swagger ui
            "/v3/api-docs/**",
            "/swagger-resources/**",
            "/configuration/**",
            "/swagger-ui.html",
            "/configuration/security/**",
            "/swagger-ui/**",
            "/webjars/**"
            // other public endpoints of your API may be appended to this array
    };
    private final PasswordEncoder passwordEncoder;
    private final ApplicationClientsProperties applicationClientsProperties;


    public SwaggerSecurityConfig(PasswordEncoder passwordEncoder, ApplicationClientsProperties applicationClientsProperties) {
        this.passwordEncoder = passwordEncoder;
        this.applicationClientsProperties = applicationClientsProperties;
    }


    @SuppressWarnings("unchecked")
    @Bean
    @Order(1)
    public SecurityFilterChain swaggerFilterChain(HttpSecurity http) throws Exception {
        http.securityMatcher(SWAGGER_AUTH_LIST)
                .authorizeHttpRequests(req -> req.anyRequest().permitAll())
                .httpBasic(Customizer.withDefaults())
                .logout(AbstractHttpConfigurer::disable)
                .headers(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .anonymous(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .headers(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .authenticationManager(swaggerAuthenticationManager(http, applicationClientsProperties, passwordEncoder))
                .removeConfigurer(DefaultLoginPageConfigurer.class);
        return http.build();

    }


    public static AuthenticationManager swaggerAuthenticationManager(HttpSecurity http, ApplicationClientsProperties applicationClientsProperties, PasswordEncoder passwordEncoder) throws Exception {
        AuthenticationManagerBuilder authenticationManagerBuilder =
                http.getSharedObject(AuthenticationManagerBuilder.class);

        final InMemoryUserDetailsManagerConfigurer<AuthenticationManagerBuilder> authenticationManagerBuilderInMemoryUserDetailsManagerConfigurer = authenticationManagerBuilder.inMemoryAuthentication();


        for (ApplicationClientsProperties.ApplicationClient client : applicationClientsProperties.getClients()) {
            authenticationManagerBuilderInMemoryUserDetailsManagerConfigurer.withUser(client.getUsername())
                    .password(passwordEncoder.encode(client.getPassword()))
                    .authorities(client.getAuthorities());
        }
        final AuthenticationManager authenticationManager = authenticationManagerBuilder.build();
        final ApplicationClientAuthenticationConverter converter = http.getSharedObject(ApplicationContext.class)
                .getBeanProvider(ApplicationClientAuthenticationConverter.class)
                .getIfAvailable();
        if (converter == null) {
            return authenticationManager;
        }
        return authentication -> converter.convert(authenticationManager.authenticate(authentication));
    }
}