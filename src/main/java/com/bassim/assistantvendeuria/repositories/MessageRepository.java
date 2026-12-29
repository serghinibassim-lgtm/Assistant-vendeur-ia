package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Message;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MessageRepository extends JpaRepository<Message, Long> {

    List<Message> findByConversation_IdOrderByCreatedAtAscIdAsc(Long conversationId);

    Optional<Message> findByConversation_IdAndTelegramMessageId(Long conversationId, Long telegramMessageId);

    long countByConversation_Id(Long conversationId);

    void deleteByConversation_Id(Long conversationId);
}
