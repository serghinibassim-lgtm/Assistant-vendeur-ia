package com.bassim.assistantvendeuria.ai;

import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;
import org.springframework.util.StringUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * Desactive l'auto-configuration du modele de chat quand aucune cle n'est
 * fournie (ou quand l'assistant est desactive), afin que l'application puisse
 * demarrer et retomber sur les reponses de secours Telegram.
 */
public class AiEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    private static final String CHAT_MODEL_PROPERTY = "spring.ai.model.chat";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        boolean enabled = Boolean.parseBoolean(environment.getProperty("app.ai.enabled", "true"));
        String googleApiKey = environment.getProperty("spring.ai.google.genai.api-key");
        String googleProjectId = environment.getProperty("spring.ai.google.genai.project-id");
        String openAiApiKey = environment.getProperty("spring.ai.openai.api-key");

        boolean googleConfigured = StringUtils.hasText(googleApiKey) || StringUtils.hasText(googleProjectId);
        boolean openAiConfigured = StringUtils.hasText(openAiApiKey);

        Map<String, Object> defaults = new HashMap<>();
        if (!enabled || (!googleConfigured && !openAiConfigured)) {
            defaults.put(CHAT_MODEL_PROPERTY, "none");
        } else if (openAiConfigured && !googleConfigured) {
            // Evite l'ambiguite quand les deux starters sont presents.
            defaults.put(CHAT_MODEL_PROPERTY, "openai");
        } else if (googleConfigured && !openAiConfigured) {
            defaults.put(CHAT_MODEL_PROPERTY, "google-genai");
        }

        if (!defaults.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource("aiDefaults", defaults));
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
