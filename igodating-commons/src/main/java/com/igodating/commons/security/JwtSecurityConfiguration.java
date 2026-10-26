package com.igodating.commons.security;

import com.igodating.commons.security.filters.JwtBackendAuthenticationFilter;
import com.igodating.commons.security.filters.JwtUserAuthenticationFilter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * JWT authentication every service shares: user tokens issued by the user service
 * and tokens services sign their calls to each other with.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(JwtSecurityProperties.class)
public class JwtSecurityConfiguration {

    @Bean
    public JwtUserAuthenticationFilter jwtUserAuthenticationFilter(JwtSecurityProperties properties, JsonMapper mapper) {
        return new JwtUserAuthenticationFilter(properties.userTokenKey(), new Http401AuthenticationEntryPoint(), mapper);
    }

    @Bean
    public JwtBackendAuthenticationFilter jwtBackendAuthenticationFilter(JwtSecurityProperties properties, JsonMapper mapper) {
        return new JwtBackendAuthenticationFilter(new Http401AuthenticationEntryPoint(), properties.backendTokenKey(), mapper);
    }

    // The filters belong to the security filter chain only, not to the plain servlet filters as well.
    @Bean
    public FilterRegistrationBean<JwtUserAuthenticationFilter> jwtUserAuthenticationFilterRegistration(JwtUserAuthenticationFilter filter) {
        final FilterRegistrationBean<JwtUserAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public FilterRegistrationBean<JwtBackendAuthenticationFilter> jwtBackendAuthenticationFilterRegistration(JwtBackendAuthenticationFilter filter) {
        final FilterRegistrationBean<JwtBackendAuthenticationFilter> registration = new FilterRegistrationBean<>(filter);
        registration.setEnabled(false);
        return registration;
    }

    @Bean
    public BackendHeaderThreadLocalServletExchangeFilterFunction backendHeaderFilterFunction(JsonMapper mapper,
                                                                                             @Value("${spring.application.name}") String appName,
                                                                                             JwtSecurityProperties properties) {
        return new BackendHeaderThreadLocalServletExchangeFilterFunction(mapper, appName, properties.backendTokenKey());
    }
}
