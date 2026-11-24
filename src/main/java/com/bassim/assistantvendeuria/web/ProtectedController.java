package com.bassim.assistantvendeuria.web;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/protected")
public class ProtectedController {

    @GetMapping("/hello")
    public String hello(Authentication authentication) {
        return "Bonjour " + authentication.getName() + " - acces autorise.";
    }

    @GetMapping("/user")
    @PreAuthorize("hasRole('USER') or hasRole('ADMIN')")
    public String userArea(Authentication authentication) {
        return "Zone utilisateur pour " + authentication.getName();
    }

    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public String adminArea(Authentication authentication) {
        return "Zone admin pour " + authentication.getName();
    }

    @GetMapping("/me")
    public Object me(Authentication authentication) {
        return authentication.getAuthorities();
    }
}