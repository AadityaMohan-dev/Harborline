package com.demo.trucking.service;

import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AppUserRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
public class BootstrapAdminRunner implements ApplicationRunner {
    private static final Logger logger = LoggerFactory.getLogger(BootstrapAdminRunner.class);
    private final AccountService accounts;
    private final AppUserRepository users;
    private final String email;
    private final String password;

    public BootstrapAdminRunner(AccountService accounts, AppUserRepository users,
                                @Value("${app.bootstrap-admin-email:}") String email,
                                @Value("${app.bootstrap-admin-password:}") String password) {
        this.accounts = accounts;
        this.users = users;
        this.email = email;
        this.password = password;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (accounts.hasEnabledAdmin()) {
            return;
        }
        if (email.isBlank() && password.isBlank()) {
            logger.warn("No enabled administrator exists. Configure BOOTSTRAP_ADMIN_EMAIL and "
                    + "BOOTSTRAP_ADMIN_PASSWORD before signing in.");
            return;
        }
        if (email.isBlank() || password.isBlank()) {
            throw new IllegalStateException("Set both BOOTSTRAP_ADMIN_EMAIL and BOOTSTRAP_ADMIN_PASSWORD");
        }
        if (password.length() < 12 || password.length() > 128) {
            throw new IllegalStateException("Bootstrap administrator password must be 12 to 128 characters");
        }
        if (users.existsByEmailKey(email.trim().toLowerCase(Locale.ROOT))) {
            throw new IllegalStateException("Bootstrap administrator email is already in use");
        }
        accounts.createBootstrapAdmin(email, password);
        logger.info("Created the initial administrator account from environment configuration");
    }
}
