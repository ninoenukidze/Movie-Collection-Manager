package com.moviecollection.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import com.moviecollection.entity.AppUser;

@Repository
public interface AppUserRepository extends JpaRepository<AppUser, Long> {

    // Used by Spring Security to look up the user who is signing in
    Optional<AppUser> findByUsername(String username);

    // Used when registering, to reject a username that is already taken
    boolean existsByUsername(String username);
}
