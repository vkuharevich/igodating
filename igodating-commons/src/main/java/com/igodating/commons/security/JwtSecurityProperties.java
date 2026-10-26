package com.igodating.commons.security;

import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;
import lombok.ToString;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;

@Data
@ConfigurationProperties(prefix = "jwt.keys")
@Validated
public class JwtSecurityProperties {

    /**
     * Base64 key the user service signs user tokens with; every service checks user tokens against it.
     */
    @NotEmpty
    @ToString.Exclude
    private String secretKey;
    /**
     * Key services sign their calls to each other with.
     */
    @NotEmpty
    @ToString.Exclude
    private String back2BackKey;

    public SecretKey userTokenKey() {
        return Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
    }

    public SecretKey backendTokenKey() {
        return Keys.hmacShaKeyFor(back2BackKey.getBytes(StandardCharsets.UTF_8));
    }
}
