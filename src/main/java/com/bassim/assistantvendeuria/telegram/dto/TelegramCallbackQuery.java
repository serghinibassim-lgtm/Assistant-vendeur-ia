package com.bassim.assistantvendeuria.telegram.dto;

public record TelegramCallbackQuery(
        String id,
        TelegramUser from,
        TelegramMessage message,
        String data
) {}
