package com.igodating.config;

import com.igodating.commons.security.Http401AuthenticationEntryPoint;
import com.igodating.commons.security.JwtConstants;
import com.igodating.commons.security.JwtSecurityConfiguration;
import com.igodating.commons.security.filters.JwtBackendAuthenticationFilter;
import com.igodating.commons.security.filters.JwtUserAuthenticationFilter;
import com.igodating.commons.security.models.Privilege;
import com.igodating.commons.security.models.Role;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@Import(JwtSecurityConfiguration.class)
public class SecurityConfig {

    private static final String API = "/api/v1/**";
    private static final String QUESTIONARY_TYPES = "/api/v1/questionary-type/**";
    private static final String RECOMMENDATIONS = "/api/v1/questionary/recommendations";

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   WebProperties webProperties,
                                                   JwtUserAuthenticationFilter jwtUserAuthenticationFilter,
                                                   JwtBackendAuthenticationFilter jwtBackendAuthenticationFilter) throws Exception {
        // Questionary types are the templates every user fills in, so only an admin shapes them.
        http.authorizeHttpRequests(req -> req
                        .requestMatchers(webProperties.getError().getPath()).permitAll()
                        .requestMatchers(HttpMethod.GET, API)
                        .hasAnyAuthority(Privilege.READ_QUESTIONARY.name(), JwtConstants.BACKEND_AUTHORITY)
                        .requestMatchers(HttpMethod.POST, RECOMMENDATIONS)
                        .hasAnyAuthority(Privilege.READ_QUESTIONARY.name(), JwtConstants.BACKEND_AUTHORITY)
                        .requestMatchers(QUESTIONARY_TYPES)
                        .hasAnyAuthority(Role.ADMIN.name(), JwtConstants.BACKEND_AUTHORITY)
                        .requestMatchers(API)
                        .hasAnyAuthority(Privilege.WRITE_QUESTIONARY.name(), JwtConstants.BACKEND_AUTHORITY)
                        .anyRequest().permitAll())
                .headers(AbstractHttpConfigurer::disable)
                .sessionManagement(x -> x.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .logout(AbstractHttpConfigurer::disable)
                .csrf(AbstractHttpConfigurer::disable)
                .exceptionHandling(x -> x.authenticationEntryPoint(new Http401AuthenticationEntryPoint()))
                .addFilterAt(jwtUserAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(jwtBackendAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
