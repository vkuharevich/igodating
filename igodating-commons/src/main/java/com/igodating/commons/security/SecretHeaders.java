package com.igodating.commons.security;

import lombok.experimental.UtilityClass;
import org.springframework.http.HttpHeaders;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Tokens stay out of the logs: anyone who reads them could act as the user or as a service.
 */
@UtilityClass
public class SecretHeaders {

    private static final String MASK = "***";

    public boolean isSecret(String headerName) {
        return HttpHeaders.AUTHORIZATION.equalsIgnoreCase(headerName)
                || JwtConstants.HEADER_BACKEND_AUTHORIZATION.equalsIgnoreCase(headerName);
    }

    public String mask(String headerName, String value) {
        return isSecret(headerName) ? MASK : value;
    }

    public Map<String, Object> mask(HttpHeaders headers) {
        final Map<String, Object> masked = new LinkedHashMap<>();
        if (headers != null) {
            headers.forEach((name, values) -> masked.put(name, isSecret(name) ? MASK : values));
        }
        return masked;
    }
}
