package com.bassim.assistantvendeuria.telegram.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SetWebhookRequest(
        String url,
        @JsonProperty("secret_token") String secretToken,
        @JsonProperty("allowed_updates") List<String> allowedUpdates
) {}
