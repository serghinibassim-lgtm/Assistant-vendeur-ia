package com.bassim.assistantvendeuria.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Parametres modifiables de l'assistant IA.
 *
 * Une seule ligne est stockee (id = 1). Tant qu'aucune ligne n'existe,
 * les valeurs par defaut viennent de {@code app.ai.*} (voir AiProperties).
 */
@Entity
@Data
@Table(name = "assistant_settings")
@AllArgsConstructor
@NoArgsConstructor
public class AssistantSettings {

    public static final long SINGLETON_ID = 1L;

    @Id
    private Long id = SINGLETON_ID;

    @Column(nullable = false)
    private boolean enabled = true;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String systemPrompt;

    @Column(nullable = false, length = 1000)
    private String fallbackMessage;

    @Column(nullable = false)
    private int historyLimit = 20;

    @Column(nullable = false)
    private int maxSearchResults = 8;

    @Column(nullable = false)
    private int pendingOrderTtlMinutes = 30;

    @Column(nullable = false)
    private LocalDateTime updatedAt = LocalDateTime.now();
}
