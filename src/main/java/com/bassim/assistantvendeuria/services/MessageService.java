package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.MessageRequestDTO;
import com.bassim.assistantvendeuria.dto.MessageResponseDTO;
import com.bassim.assistantvendeuria.entities.Conversation;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.entities.Message;
import com.bassim.assistantvendeuria.entities.User;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.RoleName;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.exception.BusinessException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.ConversationRepository;
import com.bassim.assistantvendeuria.repositories.MessageRepository;
import com.bassim.assistantvendeuria.repositories.UserRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class MessageService {

    private final MessageRepository messageRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    public MessageService(MessageRepository messageRepository,
                          ConversationRepository conversationRepository,
                          UserRepository userRepository,
                          ApplicationEventPublisher eventPublisher) {
        this.messageRepository = messageRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public MessageResponseDTO add(Long conversationId, MessageRequestDTO dto, String actorEmail) {
        Conversation conversation = conversationRepository.findById(conversationId)
                .orElseThrow(() -> new ResourceNotFoundException("Conversation introuvable : " + conversationId));

        if (dto.telegramMessageId() != null) {
            Message existing = messageRepository
                    .findByConversation_IdAndTelegramMessageId(conversationId, dto.telegramMessageId())
                    .orElse(null);
            if (existing != null) {
                return toResponse(existing);
            }
        }

        if (conversation.getStatus() == ConversationStatus.CLOSED) {
            throw new BusinessException("Impossible d'ajouter un message a une conversation cloturee");
        }

        // L'IA peut encore enregistrer son dernier message lorsqu'un transfert humain
        // vient d'etre demande (WAITING_AGENT), mais plus du tout en prise en charge humaine.
        if (dto.senderType() == SenderType.AI && conversation.getStatus() == ConversationStatus.HUMAN_ACTIVE) {
            throw new BusinessException("L'IA est desactivee pour cette conversation");
        }

        User sentBy = null;
        if (dto.senderType() == SenderType.HUMAN) {
            sentBy = resolveHumanSender(actorEmail);
        }

        Message message = new Message();
        message.setConversation(conversation);
        message.setSenderType(dto.senderType());
        message.setMessageType(dto.messageType() != null ? dto.messageType() : MessageType.TEXT);
        message.setContent(dto.content());
        message.setTelegramMessageId(dto.telegramMessageId());
        message.setSentBy(sentBy);
        message.setCreatedAt(LocalDateTime.now());

        Message saved = messageRepository.save(message);

        if (dto.senderType() == SenderType.HUMAN) {
            conversation.setAssignedAgent(sentBy);
            conversation.setStatus(ConversationStatus.HUMAN_ACTIVE);
        }
        conversation.setUpdatedAt(LocalDateTime.now());
        conversationRepository.save(conversation);

        if (dto.senderType() == SenderType.HUMAN) {
            Customer customer = conversation.getCustomer();
            String chatId = customer != null ? customer.getTelegramChatId() : null;
            if (StringUtils.hasText(chatId)) {
                eventPublisher.publishEvent(new HumanMessageCreatedEvent(
                        conversationId, chatId, dto.content()));
            }
        }

        return toResponse(saved);
    }

    public List<MessageResponseDTO> findByConversationId(Long conversationId) {
        if (!conversationRepository.existsById(conversationId)) {
            throw new ResourceNotFoundException("Conversation introuvable : " + conversationId);
        }
        return messageRepository.findByConversation_IdOrderByCreatedAtAscIdAsc(conversationId)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private User resolveHumanSender(String actorEmail) {
        if (actorEmail == null || actorEmail.isBlank()) {
            throw new BusinessException("Un message humain doit etre associe a un utilisateur authentifie");
        }
        User user = userRepository.findByEmail(actorEmail)
                .orElseThrow(() -> new ResourceNotFoundException("Utilisateur introuvable : " + actorEmail));
        boolean isAgent = user.getRoles() != null && user.getRoles().stream()
                .anyMatch(role -> role.getRole() == RoleName.ADMIN || role.getRole() == RoleName.SELLER);
        if (!isAgent) {
            throw new BusinessException("Seuls les ADMIN ou SELLER peuvent envoyer un message humain");
        }
        return user;
    }

    private MessageResponseDTO toResponse(Message message) {
        User sentBy = message.getSentBy();
        return new MessageResponseDTO(
                message.getId(),
                message.getConversation() != null ? message.getConversation().getId() : null,
                message.getSenderType(),
                message.getMessageType(),
                message.getContent(),
                sentBy != null ? sentBy.getId() : null,
                fullName(sentBy),
                message.getTelegramMessageId(),
                message.getCreatedAt()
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
