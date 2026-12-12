package com.bassim.assistantvendeuria.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Trace les updates Telegram deja traites pour garantir l'idempotence.
 */
@Entity
@Data
@Table(name = "telegram_update_logs")
@AllArgsConstructor
@NoArgsConstructor
public class TelegramUpdateLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "update_id", nullable = false, unique = true)
    private Long updateId;

    @Column(nullable = false)
    private LocalDateTime receivedAt = LocalDateTime.now();
}
