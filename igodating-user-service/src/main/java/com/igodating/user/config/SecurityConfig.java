package com.igodating.user.config;

import com.igodating.commons.security.Http401AuthenticationEntryPoint;
import com.igodating.commons.security.JwtConstants;
import com.igodating.commons.security.JwtSecurityConfiguration;
import com.igodating.commons.security.filters.JwtBackendAuthenticationFilter;
import com.igodating.commons.security.filters.JwtUserAuthenticationFilter;
import com.igodating.commons.security.models.Privilege;
import com.igodating.user.api.UserRoutes;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.web.WebProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.NegatedRequestMatcher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true)
@Import(JwtSecurityConfiguration.class)
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }

    @Configuration(proxyBeanMethods = false)
    static class MainSecurityConfig {
        private final JwtUserAuthenticationFilter jwtUserAuthenticationFilter;
        private final JwtBackendAuthenticationFilter jwtBackendAuthenticationFilter;
        private final boolean swaggerEnabled;

        MainSecurityConfig(JwtUserAuthenticationFilter jwtUserAuthenticationFilter,
                           JwtBackendAuthenticationFilter jwtBackendAuthenticationFilter,
                           @Value("${springdoc.api-docs.enabled:false}") boolean swaggerEnabled) {
            this.jwtUserAuthenticationFilter = jwtUserAuthenticationFilter;
            this.jwtBackendAuthenticationFilter = jwtBackendAuthenticationFilter;
            this.swaggerEnabled = swaggerEnabled;
            // A client still sending its expired token must be able to log in again.
            this.jwtUserAuthenticationFilter.setRequestMatcher(new NegatedRequestMatcher(
                    PathPatternRequestMatcher.withDefaults().matcher(HttpMethod.POST, UserRoutes.GENERATE_TOKEN)));
        }

        @Bean
        public SecurityFilterChain securityFilterChain(HttpSecurity http, WebProperties webProperties) throws Exception {
            var config = http.authorizeHttpRequests(req ->
                    req.requestMatchers(webProperties.getError().getPath()).permitAll()
                            .requestMatchers(HttpMethod.POST, UserRoutes.USERS)
                            .hasAnyAuthority(Privilege.WRITE_USERS.name(), JwtConstants.BACKEND_AUTHORITY)
                            .requestMatchers(HttpMethod.GET, UserRoutes.USERS, UserRoutes.USERS + "/**")
                            .hasAnyAuthority(Privilege.READ_USERS.name(), JwtConstants.BACKEND_AUTHORITY)
                            .anyRequest().permitAll());
            config
                    .headers(AbstractHttpConfigurer::disable)
                    .sessionManagement(x -> x.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                    .logout(AbstractHttpConfigurer::disable)
                    .csrf(AbstractHttpConfigurer::disable)
                    .exceptionHandling(x -> x.authenticationEntryPoint(new Http401AuthenticationEntryPoint()))
                    .addFilterAt(jwtUserAuthenticationFilter, UsernamePasswordAuthenticationFilter.class)
                    .addFilterBefore(jwtBackendAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
            if (swaggerEnabled) {
                http.httpBasic(Customizer.withDefaults());
            }
            return http.build();
        }
    }
}
