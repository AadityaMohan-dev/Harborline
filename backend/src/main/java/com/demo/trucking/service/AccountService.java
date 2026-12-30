package com.demo.trucking.service;

import com.demo.trucking.dto.AuthUserDto;
import com.demo.trucking.dto.CreateUserRequest;
import com.demo.trucking.dto.UserAccountDto;
import com.demo.trucking.exception.ApiException;
import com.demo.trucking.model.AppUser;
import com.demo.trucking.model.Role;
import com.demo.trucking.repository.AppUserRepository;
import com.demo.trucking.repository.ContainerRepository;
import com.demo.trucking.repository.TransporterRepository;
import com.demo.trucking.security.AppUserPrincipal;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AccountService {
    private final AppUserRepository users;
    private final TransporterRepository transporters;
    private final ContainerRepository containers;
    private final PasswordEncoder passwordEncoder;

    public AccountService(AppUserRepository users, TransporterRepository transporters,
                          ContainerRepository containers, PasswordEncoder passwordEncoder) {
        this.users = users;
        this.transporters = transporters;
        this.containers = containers;
        this.passwordEncoder = passwordEncoder;
    }

    public AuthUserDto toAuthDto(AppUserPrincipal principal) {
        return new AuthUserDto(principal.id(), principal.email(), principal.role(),
                principal.transporterId(), principal.customerName());
    }

    @Transactional(readOnly = true)
    public List<UserAccountDto> listUsers() {
        return users.findAllByOrderByEmailKeyAsc().stream().map(this::toDto).toList();
    }

    @Transactional
    public UserAccountDto createUser(CreateUserRequest request) {
        String email = request.email().trim();
        String emailKey = email.toLowerCase(Locale.ROOT);
        if (users.existsByEmailKey(emailKey)) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }

        String transporterId = trimToNull(request.transporterId());
        String customerName = trimToNull(request.customerName());
        validateScope(request.role(), transporterId, customerName);

        AppUser user = new AppUser(UUID.randomUUID().toString(), email, emailKey,
                passwordEncoder.encode(request.password()), request.role(), transporterId,
                customerName, true, Instant.now());
        try {
            return toDto(users.saveAndFlush(user));
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "An account with this email already exists");
        }
    }

    @Transactional
    public void disableUser(String userId, AppUserPrincipal actingAdmin) {
        AppUser user = users.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "User not found"));
        if (user.id().equals(actingAdmin.id())) {
            throw new ApiException(HttpStatus.CONFLICT, "You cannot disable your own account");
        }
        if (!user.enabled()) {
            return;
        }
        if (user.role() == Role.ADMIN) {
            List<AppUser> activeAdmins = users.lockEnabledUsersByRole(Role.ADMIN);
            if (activeAdmins.size() <= 1) {
                throw new ApiException(HttpStatus.CONFLICT, "The last enabled administrator cannot be disabled");
            }
        }
        user.disable();
    }

    @Transactional(readOnly = true)
    public boolean hasEnabledAdmin() {
        return users.countByRoleAndEnabledTrue(Role.ADMIN) > 0;
    }

    @Transactional
    public void createBootstrapAdmin(String email, String rawPassword) {
        String normalizedEmail = email.trim();
        String emailKey = normalizedEmail.toLowerCase(Locale.ROOT);
        if (users.existsByEmailKey(emailKey)) {
            throw new IllegalStateException("Bootstrap administrator email is already in use");
        }
        users.save(new AppUser(UUID.randomUUID().toString(), normalizedEmail, emailKey,
                passwordEncoder.encode(rawPassword), Role.ADMIN, null, null, true, Instant.now()));
    }

    private void validateScope(Role role, String transporterId, String customerName) {
        if (role == Role.TRANSPORTER_OPERATOR) {
            if (transporterId == null || customerName != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "A transporter operator must be scoped to exactly one transporter");
            }
            if (!transporters.existsById(transporterId)) {
                throw new ApiException(HttpStatus.NOT_FOUND, "Transporter not found");
            }
            return;
        }
        if (role == Role.CUSTOMER_READ_ONLY) {
            if (customerName == null || transporterId != null) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "A customer account must be scoped to exactly one customer");
            }
            if (!containers.existsByCustomerNameIgnoreCase(customerName)) {
                throw new ApiException(HttpStatus.BAD_REQUEST,
                        "Customer name must match an existing shipment customer");
            }
            return;
        }
        if (transporterId != null || customerName != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "This role does not accept a customer or transporter scope");
        }
    }

    private UserAccountDto toDto(AppUser user) {
        return new UserAccountDto(user.id(), user.email(), user.role(), user.transporterId(),
                user.customerName(), user.enabled(), user.createdAt());
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
