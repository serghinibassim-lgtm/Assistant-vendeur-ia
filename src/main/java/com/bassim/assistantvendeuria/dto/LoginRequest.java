package com.bassim.assistantvendeuria.dto;

public record LoginRequest(
        String email,
        String password
) {
}