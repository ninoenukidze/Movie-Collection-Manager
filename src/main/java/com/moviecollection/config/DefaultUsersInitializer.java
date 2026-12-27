package com.moviecollection.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

import com.moviecollection.entity.Role;
import com.moviecollection.service.UserService;

/**
 * Creates two accounts on startup (only if they do not exist yet), so the secured endpoints can be tried
 * right away from Swagger UI or Postman. Usernames and passwords come from application.properties.
 */
@Component
public class DefaultUsersInitializer implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DefaultUsersInitializer.class);

    private final UserService userService;
    private final String adminUsername;
    private final String adminPassword;
    private final String userUsername;
    private final String userPassword;

    public DefaultUsersInitializer(UserService userService,
                                   @Value("${app.security.admin.username}") String adminUsername,
                                   @Value("${app.security.admin.password}") String adminPassword,
                                   @Value("${app.security.user.username}") String userUsername,
                                   @Value("${app.security.user.password}") String userPassword) {
        this.userService = userService;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.userUsername = userUsername;
        this.userPassword = userPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        createIfMissing(adminUsername, adminPassword, Role.ADMIN);
        createIfMissing(userUsername, userPassword, Role.USER);
    }

    private void createIfMissing(String username, String password, Role role) {
        if (!userService.userExists(username)) {
            userService.createUser(username, password, role);
            log.info("Created default {} account '{}'", role, username);
        }
    }
}
