package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.ConversationRequestDTO;
import com.bassim.assistantvendeuria.dto.ConversationResponseDTO;
import com.bassim.assistantvendeuria.dto.MessageRequestDTO;
import com.bassim.assistantvendeuria.dto.MessageResponseDTO;
import com.bassim.assistantvendeuria.entities.Conversation;
import com.bassim.assistantvendeuria.entities.Customer;
import com.bassim.assistantvendeuria.entities.Message;
import com.bassim.assistantvendeuria.entities.Role;
import com.bassim.assistantvendeuria.entities.User;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.RoleName;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.exception.BusinessException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.ConversationRepository;
import com.bassim.assistantvendeuria.repositories.CustomerRepository;
import com.bassim.assistantvendeuria.repositories.MessageRepository;
import com.bassim.assistantvendeuria.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ConversationMessageServiceTest {

    @Mock
    private ConversationRepository conversationRepository;

    @Mock
    private MessageRepository messageRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private ApplicationEventPublisher eventPublisher;

    @InjectMocks
    private ConversationService conversationService;

    @InjectMocks
    private MessageService messageService;

    @Test
    void createConversationReturnsAiActiveConversation() {
        Customer customer = customer(1L, "Ahmed Ould Mohamed");
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> {
            Conversation conversation = invocation.getArgument(0);
            conversation.setId(10L);
            return conversation;
        });

        ConversationResponseDTO response = conversationService.create(new ConversationRequestDTO(1L));

        assertThat(response.id()).isEqualTo(10L);
        assertThat(response.customerId()).isEqualTo(1L);
        assertThat(response.customerName()).isEqualTo("Ahmed Ould Mohamed");
        assertThat(response.status()).isEqualTo(ConversationStatus.AI_ACTIVE);
    }

    @Test
    void createConversationWithUnknownCustomerThrows() {
        when(customerRepository.findById(99L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> conversationService.create(new ConversationRequestDTO(99L)))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void getOrCreateReturnsExistingOpenConversation() {
        Conversation existing = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.AI_ACTIVE);
        when(conversationRepository.findFirstByCustomer_IdAndStatusNotOrderByUpdatedAtDesc(
                1L, ConversationStatus.CLOSED)).thenReturn(Optional.of(existing));

        Conversation result = conversationService.getOrCreateOpenConversation(1L);

        assertThat(result).isSameAs(existing);
        verify(conversationRepository, never()).save(any(Conversation.class));
    }

    @Test
    void getOrCreateCreatesNewConversationWhenNoneIsOpen() {
        Customer customer = customer(1L, "Ahmed");
        when(conversationRepository.findFirstByCustomer_IdAndStatusNotOrderByUpdatedAtDesc(
                1L, ConversationStatus.CLOSED)).thenReturn(Optional.empty());
        when(customerRepository.findById(1L)).thenReturn(Optional.of(customer));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> {
            Conversation conversation = invocation.getArgument(0);
            conversation.setId(11L);
            return conversation;
        });

        Conversation result = conversationService.getOrCreateOpenConversation(1L);

        assertThat(result.getId()).isEqualTo(11L);
        assertThat(result.getStatus()).isEqualTo(ConversationStatus.AI_ACTIVE);
        assertThat(result.getCustomer()).isSameAs(customer);
    }

    @Test
    void assignAgentSetsHumanActiveAndAssignedAgent() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.WAITING_AGENT);
        User agent = agent("agent-1", "Leila", "Haddad", RoleName.SELLER);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));
        when(userRepository.findById("agent-1")).thenReturn(Optional.of(agent));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ConversationResponseDTO response = conversationService.assignAgent(10L, "agent-1");

        assertThat(response.status()).isEqualTo(ConversationStatus.HUMAN_ACTIVE);
        assertThat(response.assignedAgentId()).isEqualTo("agent-1");
        assertThat(response.assignedAgentName()).isEqualTo("Leila Haddad");
        assertThat(conversation.getAssignedAgent()).isSameAs(agent);
    }

    @Test
    void assignAgentWithUserRoleThrows() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.WAITING_AGENT);
        User user = agent("user-1", "Simple", "User", RoleName.USER);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));
        when(userRepository.findById("user-1")).thenReturn(Optional.of(user));

        assertThatThrownBy(() -> conversationService.assignAgent(10L, "user-1"))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void updateStatusToAiActiveClearsAssignedAgent() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.HUMAN_ACTIVE);
        conversation.setAssignedAgent(agent("agent-1", "Leila", "Haddad", RoleName.SELLER));
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ConversationResponseDTO response = conversationService.updateStatus(10L, ConversationStatus.AI_ACTIVE);

        assertThat(response.status()).isEqualTo(ConversationStatus.AI_ACTIVE);
        assertThat(response.assignedAgentId()).isNull();
        assertThat(conversation.getAssignedAgent()).isNull();
    }

    @Test
    void updateStatusOnClosedConversationThrows() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.CLOSED);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));

        assertThatThrownBy(() -> conversationService.updateStatus(10L, ConversationStatus.AI_ACTIVE))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cloturee");
        verify(conversationRepository, never()).save(any(Conversation.class));
    }

    @Test
    void assignAgentOnClosedConversationThrows() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.CLOSED);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));

        assertThatThrownBy(() -> conversationService.assignAgent(10L, "agent-1"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("cloturee");
        verify(userRepository, never()).findById(any());
        verify(conversationRepository, never()).save(any(Conversation.class));
    }

    @Test
    void addDuplicateTelegramMessageReturnsExistingWithoutSaving() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.AI_ACTIVE);
        Message existing = message(100L, conversation, SenderType.CUSTOMER, "Bonjour", LocalDateTime.now());
        existing.setTelegramMessageId(500L);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));
        when(messageRepository.findByConversation_IdAndTelegramMessageId(10L, 500L))
                .thenReturn(Optional.of(existing));

        MessageResponseDTO response = messageService.add(10L,
                new MessageRequestDTO(SenderType.CUSTOMER, MessageType.TEXT, "Bonjour", 500L), null);

        assertThat(response.id()).isEqualTo(100L);
        verify(messageRepository, never()).save(any(Message.class));
        verify(conversationRepository, never()).save(any(Conversation.class));
    }

    @Test
    void addCustomerMessageUpdatesConversation() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.AI_ACTIVE);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));
        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> {
            Message message = invocation.getArgument(0);
            message.setId(100L);
            return message;
        });
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MessageResponseDTO response = messageService.add(10L,
                new MessageRequestDTO(SenderType.CUSTOMER, MessageType.TEXT, "Bonjour", null), null);

        assertThat(response.id()).isEqualTo(100L);
        assertThat(response.conversationId()).isEqualTo(10L);
        assertThat(response.senderType()).isEqualTo(SenderType.CUSTOMER);
        assertThat(response.content()).isEqualTo("Bonjour");
        assertThat(conversation.getStatus()).isEqualTo(ConversationStatus.AI_ACTIVE);
        verify(conversationRepository).save(conversation);
    }

    @Test
    void addAiMessageWhenHumanActiveThrows() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.HUMAN_ACTIVE);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));

        assertThatThrownBy(() -> messageService.add(10L,
                new MessageRequestDTO(SenderType.AI, MessageType.TEXT, "Bonjour", null), null))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("IA");
    }

    @Test
    void addMessageToClosedConversationThrows() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.CLOSED);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));

        assertThatThrownBy(() -> messageService.add(10L,
                new MessageRequestDTO(SenderType.CUSTOMER, MessageType.TEXT, "Bonjour", null), null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void addHumanMessageAssignsAgentAndActivatesHumanTakeover() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.AI_ACTIVE);
        User seller = agent("seller-1", "Leila", "Haddad", RoleName.SELLER);
        seller.setEmail("seller@example.com");
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));
        when(userRepository.findByEmail("seller@example.com")).thenReturn(Optional.of(seller));
        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> {
            Message message = invocation.getArgument(0);
            message.setId(101L);
            return message;
        });
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        MessageResponseDTO response = messageService.add(10L,
                new MessageRequestDTO(SenderType.HUMAN, MessageType.TEXT, "Je prends le relais", null),
                "seller@example.com");

        assertThat(response.sentById()).isEqualTo("seller-1");
        assertThat(response.sentByName()).isEqualTo("Leila Haddad");
        assertThat(conversation.getStatus()).isEqualTo(ConversationStatus.HUMAN_ACTIVE);
        assertThat(conversation.getAssignedAgent()).isSameAs(seller);
    }

    @Test
    void addHumanMessagePublishesTelegramDeliveryEvent() {
        Customer customer = customer(1L, "Ahmed");
        customer.setTelegramChatId("555");
        Conversation conversation = conversation(10L, customer, ConversationStatus.AI_ACTIVE);
        User seller = agent("seller-1", "Leila", "Haddad", RoleName.SELLER);
        seller.setEmail("seller@example.com");
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));
        when(userRepository.findByEmail("seller@example.com")).thenReturn(Optional.of(seller));
        when(messageRepository.save(any(Message.class))).thenAnswer(invocation -> {
            Message message = invocation.getArgument(0);
            message.setId(102L);
            return message;
        });
        when(conversationRepository.save(any(Conversation.class))).thenAnswer(invocation -> invocation.getArgument(0));

        messageService.add(10L,
                new MessageRequestDTO(SenderType.HUMAN, MessageType.TEXT, "Je prends le relais", null),
                "seller@example.com");

        org.mockito.ArgumentCaptor<HumanMessageCreatedEvent> captor =
                org.mockito.ArgumentCaptor.forClass(HumanMessageCreatedEvent.class);
        verify(eventPublisher).publishEvent(captor.capture());
        assertThat(captor.getValue().conversationId()).isEqualTo(10L);
        assertThat(captor.getValue().chatId()).isEqualTo("555");
        assertThat(captor.getValue().content()).isEqualTo("Je prends le relais");
    }

    @Test
    void addHumanMessageWithoutAuthenticatedUserThrows() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.AI_ACTIVE);
        when(conversationRepository.findById(10L)).thenReturn(Optional.of(conversation));

        assertThatThrownBy(() -> messageService.add(10L,
                new MessageRequestDTO(SenderType.HUMAN, MessageType.TEXT, "Bonjour", null), null))
                .isInstanceOf(BusinessException.class);
    }

    @Test
    void findMessagesReturnsConversationHistory() {
        Conversation conversation = conversation(10L, customer(1L, "Ahmed"), ConversationStatus.AI_ACTIVE);
        Message first = message(1L, conversation, SenderType.CUSTOMER, "Bonjour", LocalDateTime.now());
        Message second = message(2L, conversation, SenderType.AI, "Bonjour !", LocalDateTime.now().plusMinutes(1));
        when(conversationRepository.existsById(10L)).thenReturn(true);
        when(messageRepository.findByConversation_IdOrderByCreatedAtAscIdAsc(10L))
                .thenReturn(List.of(first, second));

        List<MessageResponseDTO> history = messageService.findByConversationId(10L);

        assertThat(history).hasSize(2);
        assertThat(history.get(0).content()).isEqualTo("Bonjour");
        assertThat(history.get(1).senderType()).isEqualTo(SenderType.AI);
    }

    private Customer customer(Long id, String fullName) {
        Customer customer = new Customer();
        customer.setId(id);
        customer.setFullName(fullName);
        return customer;
    }

    private User agent(String id, String firstname, String lastname, RoleName roleName) {
        Role role = new Role();
        role.setRole(roleName);

        User user = new User();
        user.setId(id);
        user.setFirstname(firstname);
        user.setLastname(lastname);
        user.setEmail(firstname.toLowerCase() + "@example.com");
        user.getRoles().add(role);
        return user;
    }

    private Conversation conversation(Long id, Customer customer, ConversationStatus status) {
        Conversation conversation = new Conversation();
        conversation.setId(id);
        conversation.setCustomer(customer);
        conversation.setStatus(status);
        conversation.setCreatedAt(LocalDateTime.now());
        conversation.setUpdatedAt(LocalDateTime.now());
        return conversation;
    }

    private Message message(Long id, Conversation conversation, SenderType senderType,
                            String content, LocalDateTime createdAt) {
        Message message = new Message();
        message.setId(id);
        message.setConversation(conversation);
        message.setSenderType(senderType);
        message.setMessageType(MessageType.TEXT);
        message.setContent(content);
        message.setCreatedAt(createdAt);
        return message;
    }
}
