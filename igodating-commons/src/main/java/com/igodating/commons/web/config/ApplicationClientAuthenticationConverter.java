package com.igodating.commons.web.config;

import org.springframework.security.core.Authentication;

/**
 * Превращает успешную Basic-аутентификацию клиента из {@code app-clients} в принципала, которого понимают
 * проверки сервиса. Без него принципал — голый Spring {@code User}, и проверки по типу принципала его режут.
 */
@FunctionalInterface
public interface ApplicationClientAuthenticationConverter {

    Authentication convert(Authentication authenticated);
}
