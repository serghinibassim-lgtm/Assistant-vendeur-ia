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

@Entity
@Data
@Table(name = "customers")
@AllArgsConstructor
@NoArgsConstructor
public class Customer {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(length = 255)
    private String fullName;

    /**
     * Identifiant Telegram du chat (chat.id). Unique : un client correspond a un chat.
     */
    @Column(unique = true, length = 64)
    private String telegramChatId;

    @Column(length = 64)
    private String telegramUsername;

    @Column(length = 32)
    private String phoneNumber;
}