package com.bassim.assistantvendeuria.telegram.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramMessage(
        @JsonProperty("message_id") Long messageId,
        TelegramUser from,
        TelegramChat chat,
        Integer date,
        String text,
        String caption,
        Object photo,
        Object voice,
        Object audio,
        Object document,
        Object video,
        Object sticker
) {}
