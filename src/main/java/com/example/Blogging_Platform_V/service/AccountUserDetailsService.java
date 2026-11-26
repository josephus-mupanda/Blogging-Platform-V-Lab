package com.example.Blogging_Platform_V.service;

import com.example.Blogging_Platform_V.entity.User;
import com.example.Blogging_Platform_V.repository.UserRepository;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

// Tells Spring Security how to find a user for the login: by username, in PostgreSQL.
@Service
public class AccountUserDetailsService implements UserDetailsService {
    private final UserRepository users;

    public AccountUserDetailsService(UserRepository users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String username) {
        User user = users.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("No user named " + username));
        // Spring's own User class has the same name as ours, so it is written in full.
        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPassword())   // the BCrypt hash
                .authorities(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()))
                .build();
    }
}
