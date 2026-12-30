package com.demo.trucking.security;

import com.demo.trucking.model.AppUser;
import com.demo.trucking.model.Role;
import java.io.Serial;
import java.io.Serializable;
import java.util.Collection;
import java.util.List;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

public final class AppUserPrincipal implements UserDetails, Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private final String id;
    private final String email;
    private final String passwordHash;
    private final Role role;
    private final String transporterId;
    private final String customerName;
    private final boolean enabled;

    public AppUserPrincipal(AppUser user) {
        id = user.id();
        email = user.email();
        passwordHash = user.passwordHash();
        role = user.role();
        transporterId = user.transporterId();
        customerName = user.customerName();
        enabled = user.enabled();
    }

    public String id() { return id; }
    public String email() { return email; }
    public Role role() { return role; }
    public String transporterId() { return transporterId; }
    public String customerName() { return customerName; }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.name()));
    }

    @Override
    public String getPassword() { return passwordHash; }

    @Override
    public String getUsername() { return email; }

    @Override
    public boolean isAccountNonExpired() { return true; }

    @Override
    public boolean isAccountNonLocked() { return true; }

    @Override
    public boolean isCredentialsNonExpired() { return true; }

    @Override
    public boolean isEnabled() { return enabled; }
}
