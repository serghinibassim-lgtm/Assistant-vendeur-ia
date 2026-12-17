package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.ai.AiProperties;
import com.bassim.assistantvendeuria.dto.AssistantSettingsDTO;
import com.bassim.assistantvendeuria.entities.AssistantSettings;
import com.bassim.assistantvendeuria.repositories.AssistantSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssistantSettingsServiceTest {

    @Mock
    private AssistantSettingsRepository repository;

    private AiProperties properties;
    private AssistantSettingsService service;

    @BeforeEach
    void setUp() {
        properties = new AiProperties();
        properties.setEnabled(true);
        properties.setHistoryLimit(15);
        properties.setMaxSearchResults(6);
        properties.setPendingOrderTtlMinutes(45);
        service = new AssistantSettingsService(repository, properties);
    }

    @Test
    void currentFallsBackToPropertiesWhenNoSettingsSaved() {
        when(repository.findById(AssistantSettings.SINGLETON_ID)).thenReturn(Optional.empty());

        AssistantSettingsService.RuntimeSettings runtime = service.current();

        assertThat(runtime.enabled()).isTrue();
        assertThat(runtime.systemPrompt()).isEqualTo(properties.getSystemPrompt());
        assertThat(runtime.fallbackMessage()).isEqualTo(properties.getFallbackMessage());
        assertThat(runtime.historyLimit()).isEqualTo(15);
        assertThat(runtime.maxSearchResults()).isEqualTo(6);
        assertThat(runtime.pendingOrderTtlMinutes()).isEqualTo(45);
    }

    @Test
    void getReturnsStoredSettingsWhenPresent() {
        AssistantSettings stored = new AssistantSettings(AssistantSettings.SINGLETON_ID, false, "Prompt stocke",
                "Fallback stocke", 5, 3, 10, LocalDateTime.now());
        when(repository.findById(AssistantSettings.SINGLETON_ID)).thenReturn(Optional.of(stored));

        AssistantSettingsDTO dto = service.get();

        assertThat(dto.enabled()).isFalse();
        assertThat(dto.systemPrompt()).isEqualTo("Prompt stocke");
        assertThat(dto.fallbackMessage()).isEqualTo("Fallback stocke");
        assertThat(dto.historyLimit()).isEqualTo(5);
        assertThat(dto.maxSearchResults()).isEqualTo(3);
        assertThat(dto.pendingOrderTtlMinutes()).isEqualTo(10);
    }

    @Test
    void updateCreatesSingletonRowAndTrimsTexts() {
        when(repository.findById(AssistantSettings.SINGLETON_ID)).thenReturn(Optional.empty());
        when(repository.save(any(AssistantSettings.class))).thenAnswer(invocation -> invocation.getArgument(0));

        AssistantSettingsDTO saved = service.update(new AssistantSettingsDTO(
                false, "  Nouveau prompt  ", "  Nouveau fallback  ", 10, 5, 15));

        assertThat(saved.enabled()).isFalse();
        assertThat(saved.systemPrompt()).isEqualTo("Nouveau prompt");
        assertThat(saved.fallbackMessage()).isEqualTo("Nouveau fallback");
        assertThat(saved.historyLimit()).isEqualTo(10);
        assertThat(saved.maxSearchResults()).isEqualTo(5);
        assertThat(saved.pendingOrderTtlMinutes()).isEqualTo(15);
        verify(repository).save(any(AssistantSettings.class));
    }
}
