package com.igodating.commons.security.filters;

import com.igodating.commons.security.JwtConstants;
import com.igodating.commons.security.models.JwtAuthenticationToken;
import com.igodating.commons.security.models.JwtUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.IncorrectClaimException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationDetailsSource;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.authentication.Http403ForbiddenEntryPoint;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

import javax.crypto.SecretKey;
import java.io.IOException;


public class JwtUserAuthenticationFilter extends OncePerRequestFilter {
    private final AuthenticationDetailsSource<HttpServletRequest, ?> authenticationDetailsSource = new WebAuthenticationDetailsSource();
    private final JsonMapper mapper;
    private final AuthenticationEntryPoint authenticationEntryPoint;
    private final Http403ForbiddenEntryPoint http403ForbiddenEntryPoint = new Http403ForbiddenEntryPoint();
//    private PublicKey publicKey;
    private SecretKey secretKey;
    private RequestMatcher requestMatcher;

    public JwtUserAuthenticationFilter(SecretKey secretKey, AuthenticationEntryPoint authenticationEntryPoint, JsonMapper mapper) {
        this.secretKey = secretKey;
        this.authenticationEntryPoint = authenticationEntryPoint;
        this.mapper = mapper;
    }

    /**
     * Limits the token check to the requests the matcher accepts; the rest pass through untouched.
     */
    public void setRequestMatcher(RequestMatcher requestMatcher) {
        this.requestMatcher = requestMatcher;
    }

    protected String extractAuthorizationHeader(HttpServletRequest request) {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (this.authenticationIsRequired() && StringUtils.startsWithIgnoreCase(header, "bearer ")) {
            return header.substring(7);
        }
        return null;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) throws IOException, ServletException {
        String tokenValue = this.extractAuthorizationHeader(request);
        if (tokenValue == null) {
            chain.doFilter(request, response);
            return;
        }
        final boolean isAuthorized;
        try {
            try {
                final Claims claims = Jwts.parser()
                        .verifyWith(this.secretKey)
                        .clockSkewSeconds(45L)
                        .build()
                        .parseSignedClaims(tokenValue)
                        .getPayload();
                isAuthorized = this.authorizeUser(request, claims);
            } catch (ExpiredJwtException e) {
                throw new BadCredentialsException("Expired JWT", e);
            } catch (JwtException | IllegalArgumentException e) {
                throw new BadCredentialsException(e instanceof IncorrectClaimException ? "User platform/browser was changed" : "Invalid JWT signature", e);
            }
        } catch (AuthenticationException e) {
            logger.error(e);
            authenticationEntryPoint.commence(request, response, e);
            return;
        }
        if (isAuthorized) {
            chain.doFilter(request, response);
        } else {
            http403ForbiddenEntryPoint.commence(request, response, null);
        }
    }

    private boolean authorizeUser(HttpServletRequest request, Claims body) throws IOException {
        final JwtUser user = this.mapper.readValue(body.get(JwtConstants.USER, String.class), JwtUser.class);
        if (user.isBlocked()) {
            return false;
        }
        final JwtAuthenticationToken authentication = new JwtAuthenticationToken(user, user.getAuthorities());
        authentication.setDetails(authenticationDetailsSource.buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(authentication);
        return true;
    }


    protected boolean authenticationIsRequired() {
        Authentication existingAuth = SecurityContextHolder.getContext()
                .getAuthentication();

        if (existingAuth == null || !existingAuth.isAuthenticated()) {
            return true;
        }
        return existingAuth instanceof AnonymousAuthenticationToken;
    }


    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        if (this.requestMatcher != null) {
            return !requestMatcher.matches(request);
        }
        return false;
    }


}
