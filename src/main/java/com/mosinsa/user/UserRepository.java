package com.mosinsa.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    /** SELECT ... FROM USERS WHERE LOGIN_ID = ? */
    Optional<User> findByLoginId(String loginId);
}
