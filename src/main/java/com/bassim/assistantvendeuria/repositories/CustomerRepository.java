package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
    Optional<Customer> findByWhatsappNumber(String whatsappNumber);
}