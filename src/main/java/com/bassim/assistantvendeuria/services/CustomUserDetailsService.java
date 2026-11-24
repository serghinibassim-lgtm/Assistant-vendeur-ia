package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.entities.User;
import com.bassim.assistantvendeuria.repositories.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserServices userServices;

    public CustomUserDetailsService(UserServices userServices) {
        this.userServices = userServices;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        User user = userServices.loadUserByEmail(email);

        if (user == null) {
            throw new UsernameNotFoundException("Utilisateur non trouve avec l'email : " + email);
        }

        return org.springframework.security.core.userdetails.User.builder()
                .username(user.getEmail())
                .password(user.getPassword())
                .authorities(user.getRoles().stream()
                        .map(role -> "ROLE_" + role.getRole().name())
                        .toArray(String[]::new))
                .build();
    }
}