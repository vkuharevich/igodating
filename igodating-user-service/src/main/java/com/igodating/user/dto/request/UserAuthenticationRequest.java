package com.igodating.user.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.ToString;

@AllArgsConstructor
@NoArgsConstructor
@Data
@Builder
public class UserAuthenticationRequest {
    @NotBlank
    private String login;
    @NotBlank
    @ToString.Exclude
    private String password;
}
