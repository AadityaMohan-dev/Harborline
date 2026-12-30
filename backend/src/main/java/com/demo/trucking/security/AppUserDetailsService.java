package com.demo.trucking.security;

import com.demo.trucking.model.AppUser;
import com.demo.trucking.repository.AppUserRepository;
import java.util.Locale;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class AppUserDetailsService implements UserDetailsService {
    private final AppUserRepository users;

    public AppUserDetailsService(AppUserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        String emailKey = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        AppUser user = users.findByEmailKey(emailKey)
                .orElseThrow(() -> new UsernameNotFoundException("Invalid email or password"));
        return new AppUserPrincipal(user);
    }
}
