package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.CustomerRequestDTO;
import com.bassim.assistantvendeuria.dto.CustomerResponseDTO;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.exception.ResourceAlreadyExistsException;
import com.bassim.assistantvendeuria.repositories.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock
    private CustomerRepository repository;

    @InjectMocks
    private CustomerService service;

    @Test
    void createNormalizesTelegramFields() {
        when(repository.findByTelegramChatId("123")).thenReturn(Optional.empty());
        when(repository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(7L);
            return customer;
        });

        CustomerResponseDTO response = service.create(
                new CustomerRequestDTO(" Amira Ben ", " 123 ", " @amira ", " +22236000000 "));

        assertThat(response.id()).isEqualTo(7L);
        assertThat(response.fullName()).isEqualTo("Amira Ben");
        assertThat(response.telegramChatId()).isEqualTo("123");
        assertThat(response.telegramUsername()).isEqualTo("amira");
        assertThat(response.phoneNumber()).isEqualTo("+22236000000");
    }

    @Test
    void createRejectsAlreadyUsedTelegramChatId() {
        Customer existing = new Customer();
        existing.setId(1L);
        when(repository.findByTelegramChatId("123")).thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> service.create(new CustomerRequestDTO("Amira", "123", null, null)))
                .isInstanceOf(ResourceAlreadyExistsException.class)
                .hasMessageContaining("123");
        verify(repository, never()).save(any(Customer.class));
    }

    @Test
    void getOrCreateFromTelegramCreatesCustomer() {
        when(repository.findByTelegramChatId("555")).thenReturn(Optional.empty());
        when(repository.save(any(Customer.class))).thenAnswer(invocation -> {
            Customer customer = invocation.getArgument(0);
            customer.setId(9L);
            return customer;
        });

        Customer customer = service.getOrCreateFromTelegram("555", "amira", "Amira Ben");

        assertThat(customer.getId()).isEqualTo(9L);
        assertThat(customer.getTelegramChatId()).isEqualTo("555");
        assertThat(customer.getTelegramUsername()).isEqualTo("amira");
        assertThat(customer.getFullName()).isEqualTo("Amira Ben");
    }

    @Test
    void getOrCreateFromTelegramRefreshesExistingIdentity() {
        Customer existing = new Customer();
        existing.setId(9L);
        existing.setTelegramChatId("555");
        when(repository.findByTelegramChatId("555")).thenReturn(Optional.of(existing));
        when(repository.save(existing)).thenReturn(existing);

        Customer customer = service.getOrCreateFromTelegram("555", "@nouveau", "Nouveau Nom");

        assertThat(customer.getTelegramUsername()).isEqualTo("nouveau");
        assertThat(customer.getFullName()).isEqualTo("Nouveau Nom");
        verify(repository).save(existing);
    }
}
