package com.igodating.user.repository;

import com.igodating.user.dto.UserAuthenticationDto;
import com.igodating.user.entity.UserEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface UserRepository extends JpaRepository<UserEntity, Long> {

    @Query(value = """
            SELECT u
            FROM UserEntity u
            WHERE lower(u.email) = lower(:email) and not u.blocked and u.deletedAt is null
            """)
    Optional<UserAuthenticationDto> findAuthenticationDto(String email);

    @Query(value = """
            SELECT count(u) > 0
            FROM UserEntity u
            WHERE lower(u.email) = lower(:email) and u.deletedAt is null
            """)
    boolean existsActiveByEmail(String email);

    UserEntity findById(long id);
}
