package com.bassim.assistantvendeuria.telegram.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TelegramApiResponse<T>(
        boolean ok,
        T result,
        String description,
        @JsonProperty("error_code") Integer errorCode,
        TelegramResponseParameters parameters
) {}
