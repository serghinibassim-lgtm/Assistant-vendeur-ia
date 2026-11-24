package com.bassim.assistantvendeuria.dto;

import com.bassim.assistantvendeuria.entities.Role;

import java.util.Set;

public record UserResponseDTO(
        String id,
        String firstname,
        String lastname,
        String email,
        Set<String> roles
) {
}