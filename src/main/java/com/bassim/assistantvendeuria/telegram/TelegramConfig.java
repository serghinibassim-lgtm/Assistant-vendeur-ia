package com.bassim.assistantvendeuria.telegram;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

@Configuration
public class TelegramConfig {

    /**
     * Spring Boot 4 n'expose pas RestClient.Builder par defaut avec le starter
     * webmvc : on fournit un builder reutilisable (et surchargeable).
     */
    @Bean
    @ConditionalOnMissingBean(RestClient.Builder.class)
    public RestClient.Builder restClientBuilder() {
        return RestClient.builder();
    }
}
