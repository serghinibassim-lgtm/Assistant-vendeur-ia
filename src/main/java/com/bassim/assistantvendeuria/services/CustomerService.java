package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.CustomerRequestDTO;
import com.bassim.assistantvendeuria.dto.CustomerResponseDTO;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.CustomerRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository repository;

    public CustomerService(CustomerRepository repository) {
        this.repository = repository;
    }

    public CustomerResponseDTO create(CustomerRequestDTO dto) {
        Customer c = new Customer();
        c.setFullName(dto.fullName());
        c.setWhatsappNumber(dto.whatsappNumber());
        Customer saved = repository.save(c);
        return new CustomerResponseDTO(saved.getId(), saved.getFullName(), saved.getWhatsappNumber());
    }

    public Customer getOrCreate(String whatsappNumber, String fullName) {
        return repository.findByWhatsappNumber(whatsappNumber)
                .orElseGet(() -> {
                    Customer c = new Customer();
                    c.setWhatsappNumber(whatsappNumber);
                    c.setFullName(fullName);
                    return repository.save(c);
                });
    }

    public List<CustomerResponseDTO> findAll() {
        return repository.findAll().stream()
                .map(c -> new CustomerResponseDTO(c.getId(), c.getFullName(), c.getWhatsappNumber()))
                .toList();
    }

    public CustomerResponseDTO findById(Long id) {
        Customer c = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + id));
        return new CustomerResponseDTO(c.getId(), c.getFullName(), c.getWhatsappNumber());
    }

    public CustomerResponseDTO update(Long id, CustomerRequestDTO dto) {
        Customer c = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + id));
        c.setFullName(dto.fullName());
        c.setWhatsappNumber(dto.whatsappNumber());
        Customer saved = repository.save(c);
        return new CustomerResponseDTO(saved.getId(), saved.getFullName(), saved.getWhatsappNumber());
    }

    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Client introuvable : " + id);
        }
        repository.deleteById(id);
    }
}