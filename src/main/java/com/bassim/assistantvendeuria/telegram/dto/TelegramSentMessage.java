package com.bassim.assistantvendeuria.telegram.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramSentMessage(
        @JsonProperty("message_id") Long messageId
) {}
