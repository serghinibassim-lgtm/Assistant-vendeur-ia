package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.ai.AiProperties;
import com.bassim.assistantvendeuria.dto.AssistantSettingsDTO;
import com.bassim.assistantvendeuria.entities.AssistantSettings;
import com.bassim.assistantvendeuria.repositories.AssistantSettingsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Expose les parametres effectifs de l'assistant.
 *
 * La base fait foi des qu'une configuration a ete enregistree. Sinon, les
 * valeurs de {@code app.ai.*} servent de valeurs par defaut.
 */
@Service
public class AssistantSettingsService {

    private final AssistantSettingsRepository repository;
    private final AiProperties properties;

    public AssistantSettingsService(AssistantSettingsRepository repository, AiProperties properties) {
        this.repository = repository;
        this.properties = properties;
    }

    /**
     * Instantane des parametres a utiliser pour un tour de conversation.
     */
    public RuntimeSettings current() {
        return repository.findById(AssistantSettings.SINGLETON_ID)
                .map(this::toRuntime)
                .orElseGet(this::defaults);
    }

    public AssistantSettingsDTO get() {
        return repository.findById(AssistantSettings.SINGLETON_ID)
                .map(this::toDto)
                .orElseGet(this::defaultDto);
    }

    @Transactional
    public AssistantSettingsDTO update(AssistantSettingsDTO dto) {
        AssistantSettings entity = repository.findById(AssistantSettings.SINGLETON_ID)
                .orElseGet(AssistantSettings::new);
        entity.setId(AssistantSettings.SINGLETON_ID);
        entity.setEnabled(dto.enabled());
        entity.setSystemPrompt(dto.systemPrompt().trim());
        entity.setFallbackMessage(dto.fallbackMessage().trim());
        entity.setHistoryLimit(dto.historyLimit());
        entity.setMaxSearchResults(dto.maxSearchResults());
        entity.setPendingOrderTtlMinutes(dto.pendingOrderTtlMinutes());
        entity.setUpdatedAt(LocalDateTime.now());
        return toDto(repository.save(entity));
    }

    private RuntimeSettings defaults() {
        return new RuntimeSettings(
                properties.isEnabled(),
                properties.getSystemPrompt(),
                properties.getFallbackMessage(),
                properties.getHistoryLimit(),
                properties.getMaxSearchResults(),
                properties.getPendingOrderTtlMinutes()
        );
    }

    private AssistantSettingsDTO defaultDto() {
        RuntimeSettings defaults = defaults();
        return new AssistantSettingsDTO(
                defaults.enabled(),
                defaults.systemPrompt(),
                defaults.fallbackMessage(),
                defaults.historyLimit(),
                defaults.maxSearchResults(),
                defaults.pendingOrderTtlMinutes()
        );
    }

    private AssistantSettingsDTO toDto(AssistantSettings entity) {
        return new AssistantSettingsDTO(
                entity.isEnabled(),
                entity.getSystemPrompt(),
                entity.getFallbackMessage(),
                entity.getHistoryLimit(),
                entity.getMaxSearchResults(),
                entity.getPendingOrderTtlMinutes()
        );
    }

    private RuntimeSettings toRuntime(AssistantSettings entity) {
        return new RuntimeSettings(
                entity.isEnabled(),
                entity.getSystemPrompt(),
                entity.getFallbackMessage(),
                entity.getHistoryLimit(),
                entity.getMaxSearchResults(),
                entity.getPendingOrderTtlMinutes()
        );
    }

    public record RuntimeSettings(
            boolean enabled,
            String systemPrompt,
            String fallbackMessage,
            int historyLimit,
            int maxSearchResults,
            int pendingOrderTtlMinutes
    ) {
    }
}
