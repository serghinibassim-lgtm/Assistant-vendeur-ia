package com.bassim.assistantvendeuria.telegram.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramResponseParameters(
        @JsonProperty("retry_after") Integer retryAfter
) {}
