package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Conversation;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    List<Conversation> findAllByOrderByUpdatedAtDesc();

    List<Conversation> findByCustomer_IdOrderByUpdatedAtDesc(Long customerId);

    List<Conversation> findByStatusOrderByUpdatedAtDesc(ConversationStatus status);

    List<Conversation> findByCustomer_IdAndStatusOrderByUpdatedAtDesc(Long customerId, ConversationStatus status);

    List<Conversation> findByAssignedAgent_IdOrderByUpdatedAtDesc(String agentId);

    Optional<Conversation> findFirstByCustomer_IdAndStatusNotOrderByUpdatedAtDesc(Long customerId,
                                                                                 ConversationStatus status);
}
