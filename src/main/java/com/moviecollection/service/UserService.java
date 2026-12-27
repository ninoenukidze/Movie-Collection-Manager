package com.moviecollection.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.moviecollection.dto.RegisterRequest;
import com.moviecollection.dto.UserProfileResponse;
import com.moviecollection.entity.AppUser;
import com.moviecollection.entity.Role;
import com.moviecollection.exception.DuplicateResourceException;
import com.moviecollection.exception.ResourceNotFoundException;
import com.moviecollection.repository.AppUserRepository;

@Service
public class UserService {

    private static final Logger log = LoggerFactory.getLogger(UserService.class);

    private final AppUserRepository appUserRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(AppUserRepository appUserRepository, PasswordEncoder passwordEncoder) {
        this.appUserRepository = appUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    // Creates a normal (USER) account; the password is hashed with BCrypt before it is saved
    @Transactional
    public UserProfileResponse register(RegisterRequest request) {
        AppUser user = createUser(request.username(), request.password(), Role.USER);
        // Only the username and role are logged - never the password or its hash
        log.info("User registered: id={}, username='{}', role={}", user.getId(), user.getUsername(), user.getRole());
        return UserProfileResponse.from(user);
    }

    // Creates an account with the given role (also used to create the default accounts on startup)
    @Transactional
    public AppUser createUser(String username, String rawPassword, Role role) {
        if (appUserRepository.existsByUsername(username)) {
            throw new DuplicateResourceException("error.username.taken",
                    "Username '" + username + "' is already taken", username);
        }

        AppUser user = new AppUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(rawPassword));
        user.setRole(role);
        return appUserRepository.save(user);
    }

    @Transactional(readOnly = true)
    public boolean userExists(String username) {
        return appUserRepository.existsByUsername(username);
    }

    @Transactional(readOnly = true)
    public UserProfileResponse getProfile(String username) {
        return appUserRepository.findByUsername(username)
                .map(UserProfileResponse::from)
                .orElseThrow(() -> new ResourceNotFoundException("error.notFound.user", "User not found: " + username, username));
    }
}
