package com.bassim.assistantvendeuria.ai;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class AiEnvironmentPostProcessorTest {

    private final AiEnvironmentPostProcessor processor = new AiEnvironmentPostProcessor();

    @Test
    void disablesChatModelWhenApiKeyIsMissing() {
        MockEnvironment environment = new MockEnvironment();

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty("spring.ai.model.chat")).isEqualTo("none");
    }

    @Test
    void selectsGoogleWhenOnlyGoogleKeyIsPresent() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.ai.google.genai.api-key", "test-key");

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty("spring.ai.model.chat")).isEqualTo("google-genai");
    }

    @Test
    void selectsOpenAiWhenOnlyOpenAiKeyIsPresent() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.ai.openai.api-key", "test-key");

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty("spring.ai.model.chat")).isEqualTo("openai");
    }

    @Test
    void disablesChatModelWhenAssistantIsDisabled() {
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.ai.google.genai.api-key", "test-key")
                .withProperty("app.ai.enabled", "false");

        processor.postProcessEnvironment(environment, null);

        assertThat(environment.getProperty("spring.ai.model.chat")).isEqualTo("none");
    }
}
