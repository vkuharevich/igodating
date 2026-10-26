package com.igodating.user.service;

import com.igodating.commons.dto.ResponseWrapper;
import com.igodating.commons.exception.ApiErrorCode;
import com.igodating.commons.exception.FailedResponseException;
import com.igodating.commons.security.models.JwtUser;
import com.igodating.commons.security.models.Role;
import com.igodating.commons.security.models.UserAuthenticateResponse;
import com.igodating.commons.security.models.JwtAuthenticationToken;
import com.igodating.user.dto.UserAuthenticationDto;
import com.igodating.user.api.dto.UserDto;
import com.igodating.user.dto.request.UserAuthenticationRequest;
import com.igodating.user.dto.request.UserCreateRequest;
import com.igodating.user.entity.UserEntity;
import com.igodating.user.mapper.UserMapper;
import com.igodating.user.repository.RoleRepository;
import com.igodating.user.repository.UserRepository;
import com.igodating.user.util.JwtUtils;
import jakarta.persistence.EntityNotFoundException;
import lombok.AccessLevel;
import lombok.experimental.FieldDefaults;
import lombok.extern.log4j.Log4j2;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@Transactional(readOnly = true)
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
@Log4j2
public class UserService {

    private static final String WRONG_CREDENTIALS = "Wrong login or password";

    UserRepository userRepository;
    RoleRepository roleRepository;
    PasswordEncoder passwordEncoder;
    JwtUtils jwtUtils;
    UserMapper userMapper;
    // Checked against when the login is unknown, so a missing login answers as slowly as a wrong password.
    String unknownLoginPasswordHash;

    public UserService(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder,
                       JwtUtils jwtUtils, UserMapper userMapper) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtUtils = jwtUtils;
        this.userMapper = userMapper;
        this.unknownLoginPasswordHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @Transactional
    public UserAuthenticateResponse generateToken(UserAuthenticationRequest request) {
        log.debug("Request for token generation are given {}", request);
        UserEntity authenticatedUser = this.getUserEntityForAuthentication(request);
        return this.createJwt(authenticatedUser);
    }

    public UserDto getUserById(long userId) {
        log.debug("Request for getting user {} are given", userId);
        final UserEntity userEntity = this.userRepository.findById(Long.valueOf(userId))
                .orElseThrow(() -> new EntityNotFoundException("User " + userId + " not found"));
        return this.userMapper.mapUserToDto(userEntity);
    }

    @Transactional
    public long createUser(UserCreateRequest request) {
        log.debug("Request for user creation are given {}", request);
        // The email is the login, so two live accounts can't share it.
        final String email = request.getEmail().trim().toLowerCase(Locale.ROOT);
        if (this.userRepository.existsActiveByEmail(email)) {
            throw new FailedResponseException(ResponseWrapper.fail(ApiErrorCode.EMAIL_ALREADY_USED, "Email " + email + " is already used"));
        }
        final String encodedPassword = passwordEncoder.encode(request.getPassword());
        final UserEntity userEntity = this.userMapper.mapCreateRequestToUserEntity(request);
        userEntity.setEmail(email);
        userEntity.setPassword(encodedPassword);
        // Without a role the new user would hold no privileges at all.
        userEntity.getRoles().add(this.roleRepository.findByName(Role.USER)
                .orElseThrow(() -> new IllegalStateException("Role " + Role.USER + " is missing")));
        return this.userRepository.save(userEntity).getId();
    }

//    @Transactional
//    public UserAuthenticateResponse refreshToken(String token) {
//        final Claims claims = this.jwtUtils.parseJwt(token);
//
//        final Instant now = Instant.now();
//        final Instant refreshExpiration = Instant.ofEpochSecond(claims.get(JwtConstants.REFRESH_LIFETIME, Long.class));
//        if (now.compareTo(refreshExpiration) > 0) throw new RefreshTokenExpiredException();
//
//        final UUID refreshToken = UUID.fromString(claims.get(JwtConstants.REFRESH_TOKEN, String.class));
//
//
//        final Instant newRefreshExpiration = now.plus(this.jwtSigner.getRefreshLife());
//
//        final boolean tokenUpdated = this.authRepository.updateJwtToken(new RefreshTokenDto(refreshToken, newRefreshExpiration), now);
//        if (!tokenUpdated) {
//            throw new RefreshTokenExpiredException();
//        }
//        final UserDto result = this.getUserById(Long.parseLong(claims.getSubject()));
//        final JwtUser old = this.jwtSigner.extractOldToken(claims);
//        if (result.isBlocked() || result.isAccountBlocked(old.getCurrentProfile())) {
//            throw new LockedException("User name or password invalid");
//        }
//        final JwtUser newSecurityUser = this.mapUser(result, old.getCurrentProfile(), old.isMobileUser());
//        this.fillSecurityContext(newSecurityUser);
//        return new UserAuthenticateResponse(this.jwtSigner.updateJwt(newSecurityUser, new RefreshTokenDto(refreshToken, refreshExpiration)), newSecurityUser.getPrivileges());
//    }

    private UserEntity getUserEntityForAuthentication(UserAuthenticationRequest request){
        final Optional<UserAuthenticationDto> authenticationDto = userRepository.findAuthenticationDto(request.getLogin().trim());
        // The same answer for an unknown login and a wrong password, so logins can't be probed.
        final String passwordHash = authenticationDto.map(UserAuthenticationDto::getPassword).orElse(this.unknownLoginPasswordHash);
        if (!this.passwordEncoder.matches(request.getPassword(), passwordHash) || authenticationDto.isEmpty()) {
            throw new BadCredentialsException(WRONG_CREDENTIALS);
        }
        return userRepository.findById(authenticationDto.get().getId());
    }

    private UserAuthenticateResponse createJwt(UserEntity user) {
        final JwtUser jwtSecurityUser = this.userMapper.mapToJwtUser(user);
        final JwtUtils.JwtCreateResponse jwt = this.jwtUtils.createJwt(jwtSecurityUser);
        this.fillSecurityContext(jwtSecurityUser);
        return new UserAuthenticateResponse(user.getId(), jwt.getJwt(), jwtSecurityUser.getPrivileges());
    }

    private void fillSecurityContext(JwtUser jwtUser) {
        SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwtUser, jwtUser.getAuthorities()));
    }
}
