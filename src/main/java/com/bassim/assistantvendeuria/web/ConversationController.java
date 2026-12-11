package com.bassim.assistantvendeuria.web;

import com.bassim.assistantvendeuria.dto.ConversationRequestDTO;
import com.bassim.assistantvendeuria.dto.ConversationResponseDTO;
import com.bassim.assistantvendeuria.dto.MessageRequestDTO;
import com.bassim.assistantvendeuria.dto.MessageResponseDTO;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/conversations")
public class ConversationController {

    private final ConversationService conversationService;
    private final MessageService messageService;

    public ConversationController(ConversationService conversationService, MessageService messageService) {
        this.conversationService = conversationService;
        this.messageService = messageService;
    }

    @PostMapping
    public ResponseEntity<ConversationResponseDTO> create(@Valid @RequestBody ConversationRequestDTO dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(conversationService.create(dto));
    }

    @GetMapping
    public ResponseEntity<List<ConversationResponseDTO>> findAll(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) ConversationStatus status) {
        return ResponseEntity.ok(conversationService.findAll(customerId, status));
    }

    @GetMapping("/agent/{agentId}")
    public ResponseEntity<List<ConversationResponseDTO>> findByAgent(@PathVariable String agentId) {
        return ResponseEntity.ok(conversationService.findByAgent(agentId));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ConversationResponseDTO> findById(@PathVariable Long id) {
        return ResponseEntity.ok(conversationService.findById(id));
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<ConversationResponseDTO> updateStatus(@PathVariable Long id,
                                                                @RequestParam ConversationStatus status) {
        return ResponseEntity.ok(conversationService.updateStatus(id, status));
    }

    @PatchMapping("/{id}/assign")
    public ResponseEntity<ConversationResponseDTO> assignAgent(@PathVariable Long id,
                                                               @RequestParam String agentId) {
        return ResponseEntity.ok(conversationService.assignAgent(id, agentId));
    }

    @GetMapping("/{id}/messages")
    public ResponseEntity<List<MessageResponseDTO>> messages(@PathVariable Long id) {
        return ResponseEntity.ok(messageService.findByConversationId(id));
    }

    @PostMapping("/{id}/messages")
    public ResponseEntity<MessageResponseDTO> addMessage(@PathVariable Long id,
                                                         @Valid @RequestBody MessageRequestDTO dto,
                                                         Authentication authentication) {
        String actorEmail = authentication != null ? authentication.getName() : null;
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(messageService.add(id, dto, actorEmail));
    }
}
