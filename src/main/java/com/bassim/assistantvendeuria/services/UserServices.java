package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.UserRequestDTO;
import com.bassim.assistantvendeuria.dto.UserResponseDTO;
import com.bassim.assistantvendeuria.entities.Role;
import com.bassim.assistantvendeuria.entities.User;
import com.bassim.assistantvendeuria.enums.RoleName;
import com.bassim.assistantvendeuria.exception.ResourceAlreadyExistsException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.RoleRepository;
import com.bassim.assistantvendeuria.repositories.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UserServices {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;

    public UserServices(UserRepository userRepository, RoleRepository roleRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public User loadUserByEmail(String email) {
        return userRepository.findByEmail(email).orElse(null);
    }

    public UserResponseDTO createUser(UserRequestDTO request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new ResourceAlreadyExistsException("Email deja utilise : " + request.email());
        }

        Role defaultRole = roleRepository.findByRole(RoleName.USER)
                .orElseGet(() -> {
                    Role r = new Role();
                    r.setRole(RoleName.USER);
                    return roleRepository.save(r);
                });

        User user = User.builder()
                .firstname(request.firstname())
                .lastname(request.lastname())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .build();
        user.getRoles().add(defaultRole);

        return toResponse(userRepository.save(user));
    }

    public UserResponseDTO getUserById(String id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + id));
        return toResponse(user);
    }

    public UserResponseDTO getUserByEmail(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + email));
        return toResponse(user);
    }

    private UserResponseDTO toResponse(User user) {
        return new UserResponseDTO(
                user.getId(),
                user.getFirstname(),
                user.getLastname(),
                user.getEmail(),
                user.getRoles().stream().map(r -> r.getRole().name()).collect(Collectors.toSet())
        );
    }
}