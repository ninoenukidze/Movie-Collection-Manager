package com.moviecollection.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.moviecollection.dto.RegisterRequest;
import com.moviecollection.dto.UserProfileResponse;
import com.moviecollection.entity.AppUser;
import com.moviecollection.entity.Role;
import com.moviecollection.exception.DuplicateResourceException;
import com.moviecollection.repository.AppUserRepository;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private AppUserRepository appUserRepository;

    private final PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(appUserRepository, passwordEncoder);
    }

    @Test
    void register_savesUserWithBCryptHashAndUserRole() {
        when(appUserRepository.existsByUsername("alice")).thenReturn(false);
        when(appUserRepository.save(any(AppUser.class))).thenAnswer(invocation -> {
            AppUser saved = invocation.getArgument(0);
            saved.setId(5L);
            return saved;
        });

        UserProfileResponse response = userService.register(new RegisterRequest("alice", "secret123"));

        assertThat(response.id()).isEqualTo(5L);
        assertThat(response.username()).isEqualTo("alice");
        assertThat(response.role()).isEqualTo(Role.USER);

        verify(appUserRepository).save(argThat(user ->
                !user.getPassword().equals("secret123")                      // never stored in plain text
                        && passwordEncoder.matches("secret123", user.getPassword())));
    }

    @Test
    void register_rejectsTakenUsername() {
        when(appUserRepository.existsByUsername("admin")).thenReturn(true);

        assertThatThrownBy(() -> userService.register(new RegisterRequest("admin", "secret123")))
                .isInstanceOf(DuplicateResourceException.class)
                .hasMessage("Username 'admin' is already taken");

        verify(appUserRepository, never()).save(any());
    }
}
