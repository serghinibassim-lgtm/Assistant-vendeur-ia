package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Role;
import com.bassim.assistantvendeuria.enums.RoleName;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RoleRepository extends JpaRepository<Role, String> {

    Optional<Role> findByRole(RoleName role);
}