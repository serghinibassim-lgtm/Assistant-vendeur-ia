package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.ConversationRequestDTO;
import com.bassim.assistantvendeuria.dto.ConversationResponseDTO;
import com.bassim.assistantvendeuria.entities.Conversation;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.entities.User;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.RoleName;
import com.bassim.assistantvendeuria.exception.BusinessException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.ConversationRepository;
import com.bassim.assistantvendeuria.repositories.CustomerRepository;
import com.bassim.assistantvendeuria.repositories.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class ConversationService {

    private final ConversationRepository conversationRepository;
    private final CustomerRepository customerRepository;
    private final UserRepository userRepository;

    public ConversationService(ConversationRepository conversationRepository,
                               CustomerRepository customerRepository,
                               UserRepository userRepository) {
        this.conversationRepository = conversationRepository;
        this.customerRepository = customerRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public ConversationResponseDTO create(ConversationRequestDTO dto) {
        Customer customer = customerRepository.findById(dto.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + dto.customerId()));

        Conversation conversation = new Conversation();
        conversation.setCustomer(customer);
        conversation.setStatus(ConversationStatus.AI_ACTIVE);
        conversation.setCreatedAt(LocalDateTime.now());
        conversation.setUpdatedAt(LocalDateTime.now());

        return toResponse(conversationRepository.save(conversation));
    }

    public List<ConversationResponseDTO> findAll(Long customerId, ConversationStatus status) {
        List<Conversation> conversations;
        if (customerId != null && status != null) {
            conversations = conversationRepository
                    .findByCustomer_IdAndStatusOrderByUpdatedAtDesc(customerId, status);
        } else if (customerId != null) {
            conversations = conversationRepository.findByCustomer_IdOrderByUpdatedAtDesc(customerId);
        } else if (status != null) {
            conversations = conversationRepository.findByStatusOrderByUpdatedAtDesc(status);
        } else {
            conversations = conversationRepository.findAllByOrderByUpdatedAtDesc();
        }
        return conversations.stream().map(this::toResponse).toList();
    }

    public List<ConversationResponseDTO> findByAgent(String agentId) {
        return conversationRepository.findByAssignedAgent_IdOrderByUpdatedAtDesc(agentId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public ConversationResponseDTO findById(Long id) {
        return toResponse(getConversation(id));
    }

    @Transactional
    public ConversationResponseDTO updateStatus(Long id, ConversationStatus status) {
        Conversation conversation = getConversation(id);
        ensureNotClosed(conversation, "modifier le statut");
        if (status == ConversationStatus.AI_ACTIVE) {
            conversation.setAssignedAgent(null);
        }
        conversation.setStatus(status);
        conversation.setUpdatedAt(LocalDateTime.now());
        return toResponse(conversationRepository.save(conversation));
    }

    @Transactional
    public ConversationResponseDTO assignAgent(Long id, String agentId) {
        Conversation conversation = getConversation(id);
        ensureNotClosed(conversation, "affecter un agent");
        User agent = userRepository.findById(agentId)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + agentId));

        if (!isAgent(agent)) {
            throw new BusinessException("L'utilisateur affecte doit avoir le role ADMIN ou SELLER");
        }

        conversation.setAssignedAgent(agent);
        conversation.setStatus(ConversationStatus.HUMAN_ACTIVE);
        conversation.setUpdatedAt(LocalDateTime.now());
        return toResponse(conversationRepository.save(conversation));
    }

    /**
     * Retourne la conversation ouverte la plus recente du client, ou en cree une nouvelle.
     * Utilise par le flux Telegram pour rattacher un message a une conversation.
     */
    @Transactional
    public Conversation getOrCreateOpenConversation(Long customerId) {
        return conversationRepository
                .findFirstByCustomer_IdAndStatusNotOrderByUpdatedAtDesc(customerId, ConversationStatus.CLOSED)
                .orElseGet(() -> {
                    Customer customer = customerRepository.findById(customerId)
                            .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + customerId));
                    Conversation conversation = new Conversation();
                    conversation.setCustomer(customer);
                    conversation.setStatus(ConversationStatus.AI_ACTIVE);
                    conversation.setCreatedAt(LocalDateTime.now());
                    conversation.setUpdatedAt(LocalDateTime.now());
                    return conversationRepository.save(conversation);
                });
    }

    private Conversation getConversation(Long id) {
        return conversationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation introuvable : " + id));
    }

    private void ensureNotClosed(Conversation conversation, String action) {
        if (conversation.getStatus() == ConversationStatus.CLOSED) {
            throw new BusinessException("Impossible de " + action + " une conversation cloturee");
        }
    }

    private boolean isAgent(User user) {
        return user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> role.getRole() == RoleName.ADMIN || role.getRole() == RoleName.SELLER);
    }

    private ConversationResponseDTO toResponse(Conversation conversation) {
        Customer customer = conversation.getCustomer();
        User agent = conversation.getAssignedAgent();
        return new ConversationResponseDTO(
                conversation.getId(),
                customer != null ? customer.getId() : null,
                customer != null ? customer.getFullName() : null,
                conversation.getStatus(),
                agent != null ? agent.getId() : null,
                fullName(agent),
                conversation.getCreatedAt(),
                conversation.getUpdatedAt()
        );
    }

    private String fullName(User user) {
        if (user == null) {
            return null;
        }
        String firstname = user.getFirstname() != null ? user.getFirstname() : "";
        String lastname = user.getLastname() != null ? user.getLastname() : "";
        return (firstname + " " + lastname).trim();
    }
}
