package com.igodating.user.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class UserCreateRequest {

    @NotBlank
    @Size(max = 100)
    private String firstName;
    @NotBlank
    @Size(max = 100)
    private String secondName;
    @Size(max = 100)
    private String middleName;
    private LocalDateTime birthday;
    @NotBlank
    @Pattern(regexp = "\\+?\\d{7,19}")
    private String phone;
    @NotBlank
    @Email
    private String email;
    /**
     * bcrypt ignores everything past 72 bytes, so a longer password would not be checked in full.
     */
    @NotBlank
    @Size(max = 72)
    private String password;
}
