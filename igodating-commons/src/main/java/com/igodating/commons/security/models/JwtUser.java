package com.igodating.commons.security.models;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
public class JwtUser implements UserDetails, JwtUserWrapper {

    private Long id;
    private String firstName;
    private String secondName;
    private String middleName;
    private LocalDateTime birthday;
    private String phone;
    private String email;
    private String password;
    private boolean blocked;
    private Set<RoleDto> roles;
    private LocalDateTime createdAt;
    private LocalDateTime deletedAt;

    @Override
    @JsonIgnore
    public JwtUser getJwtUser() {
        return this;
    }

    @Override
    @JsonIgnore
    public boolean isBackendWrapper() {
        return false;
    }

    @Override
    @JsonIgnore
    public Collection<? extends GrantedAuthority> getAuthorities() {
        if (blocked || roles == null) return Collections.emptySet();
        return this.roles.stream()
                .flatMap(x -> Stream.concat(Stream.of(x.getName().name()), x.getPrivilegeEntities().stream().map(priv->priv.getName().name())))
                .map(SimpleGrantedAuthority::new)
                .collect(Collectors.toSet());
    }

    @JsonIgnore
    public EnumSet<Privilege> getPrivileges() {
        if (blocked || roles == null) return EnumSet.noneOf(Privilege.class);
        return this.roles.stream()
                .flatMap(x->x.getPrivilegeEntities().stream())
                .map(PrivilegeDto::getName)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Privilege.class)));
    }

    public boolean hasRole(Role role) {
        return !blocked && roles != null && roles.stream().anyMatch(x -> x.getName() == role);
    }

    @Override
    @JsonIgnore
    public String getPassword() {
        return null;
    }

    /**
     * The user id: it names the user in websocket sessions, so messages can be addressed to a single user.
     */
    @Override
    @JsonIgnore
    public String getUsername() {
        return String.valueOf(id);
    }
}
