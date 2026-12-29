package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.CustomerRequestDTO;
import com.bassim.assistantvendeuria.dto.CustomerResponseDTO;
import com.bassim.assistantvendeuria.entities.Conversation;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.entities.Order;
import com.bassim.assistantvendeuria.exception.ResourceAlreadyExistsException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.ConversationRepository;
import com.bassim.assistantvendeuria.repositories.CustomerRepository;
import com.bassim.assistantvendeuria.repositories.MessageRepository;
import com.bassim.assistantvendeuria.repositories.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class CustomerService {

    private final CustomerRepository repository;
    private final OrderRepository orderRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;

    public CustomerService(CustomerRepository repository,
                           OrderRepository orderRepository,
                           ConversationRepository conversationRepository,
                           MessageRepository messageRepository) {
        this.repository = repository;
        this.orderRepository = orderRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
    }

    @Transactional
    public CustomerResponseDTO create(CustomerRequestDTO dto) {
        String chatId = normalize(dto.telegramChatId());
        ensureChatIdAvailable(chatId, null);

        Customer customer = new Customer();
        apply(customer, dto);
        return toResponse(repository.save(customer));
    }

    /**
     * Recupere le client lie au chat Telegram ou le cree.
     * Les informations Telegram (pseudo, nom) sont rafraichies a chaque message.
     */
    @Transactional
    public Customer getOrCreateFromTelegram(String telegramChatId, String telegramUsername, String fullName) {
        if (!StringUtils.hasText(telegramChatId)) {
            throw new IllegalArgumentException("L'identifiant du chat Telegram est obligatoire");
        }

        String chatId = telegramChatId.trim();
        Customer customer = repository.findByTelegramChatId(chatId)
                .orElseGet(() -> {
                    Customer created = new Customer();
                    created.setTelegramChatId(chatId);
                    return created;
                });

        if (StringUtils.hasText(telegramUsername)) {
            customer.setTelegramUsername(normalizeUsername(telegramUsername));
        }
        if (StringUtils.hasText(fullName)) {
            customer.setFullName(fullName.trim());
        }

        return repository.save(customer);
    }

    public List<CustomerResponseDTO> findAll() {
        return repository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public CustomerResponseDTO findById(Long id) {
        return toResponse(getCustomer(id));
    }

    @Transactional
    public CustomerResponseDTO update(Long id, CustomerRequestDTO dto) {
        Customer customer = getCustomer(id);
        String chatId = normalize(dto.telegramChatId());
        ensureChatIdAvailable(chatId, id);

        apply(customer, dto);
        return toResponse(repository.save(customer));
    }

    /**
     * Supprime le client ainsi que ses donnees liees (messages, conversations, commandes)
     * pour respecter les contraintes de cle etrangere.
     */
    @Transactional
    public void delete(Long id) {
        Customer customer = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + id));

        List<Conversation> conversations = conversationRepository.findByCustomer_IdOrderByUpdatedAtDesc(id);
        for (Conversation conversation : conversations) {
            messageRepository.deleteByConversation_Id(conversation.getId());
        }
        if (!conversations.isEmpty()) {
            messageRepository.flush();
            conversationRepository.deleteAll(conversations);
            conversationRepository.flush();
        }

        List<Order> orders = orderRepository.findByCustomer(customer);
        if (!orders.isEmpty()) {
            orderRepository.deleteAll(orders);
            orderRepository.flush();
        }

        repository.delete(customer);
    }

    private Customer getCustomer(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + id));
    }

    private void apply(Customer customer, CustomerRequestDTO dto) {
        customer.setFullName(dto.fullName() != null ? dto.fullName().trim() : null);
        customer.setTelegramChatId(normalize(dto.telegramChatId()));
        customer.setTelegramUsername(normalizeUsername(dto.telegramUsername()));
        customer.setPhoneNumber(normalize(dto.phoneNumber()));
    }

    private void ensureChatIdAvailable(String chatId, Long currentCustomerId) {
        if (!StringUtils.hasText(chatId)) {
            return;
        }
        repository.findByTelegramChatId(chatId).ifPresent(existing -> {
            if (currentCustomerId == null || !existing.getId().equals(currentCustomerId)) {
                throw new ResourceAlreadyExistsException(
                        "Un client est deja associe au chat Telegram : " + chatId);
            }
        });
    }

    private CustomerResponseDTO toResponse(Customer customer) {
        return new CustomerResponseDTO(
                customer.getId(),
                customer.getFullName(),
                customer.getTelegramChatId(),
                customer.getTelegramUsername(),
                customer.getPhoneNumber()
        );
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeUsername(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String username = value.trim();
        return username.startsWith("@") ? username.substring(1) : username;
    }
}
