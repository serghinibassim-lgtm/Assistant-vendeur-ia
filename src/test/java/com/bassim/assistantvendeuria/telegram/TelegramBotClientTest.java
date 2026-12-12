package com.bassim.assistantvendeuria.telegram;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TelegramBotClientTest {

    private TelegramProperties properties;
    private MockRestServiceServer server;
    private TelegramBotClient client;

    @BeforeEach
    void setUp() {
        properties = new TelegramProperties();
        properties.getBot().setToken("123:abc");
        properties.getBot().setApiUrl("https://api.telegram.org");
        properties.getBot().setMaxAttempts(2);
        properties.getBot().setRetryBackoffMs(0);

        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new TelegramBotClient(builder, properties, new ObjectMapper());
    }

    @Test
    void splitMessageRespectsMaximumLengthAndWords() {
        properties.getBot().setMaxMessageLength(10);

        List<String> chunks = client.splitMessage("12345 67890 12345");

        assertThat(chunks).containsExactly("12345", "67890", "12345");
    }

    @Test
    void splitMessageDoesNotBreakSurrogatePairs() {
        properties.getBot().setMaxMessageLength(3);

        List<String> chunks = client.splitMessage("\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00\uD83D\uDE00");

        assertThat(chunks).allMatch(chunk -> chunk.codePointCount(0, chunk.length()) <= 3);
        assertThat(chunks).allMatch(chunk -> !chunk.isEmpty());
    }

    @Test
    void sendTextSplitsLongMessageIntoMultipleApiCalls() {
        properties.getBot().setMaxMessageLength(10);
        server.expect(requestTo("https://api.telegram.org/bot123:abc/sendMessage"))
                .andRespond(withSuccess("{\"ok\":true,\"result\":{\"message_id\":7}}", MediaType.APPLICATION_JSON));
        server.expect(requestTo("https://api.telegram.org/bot123:abc/sendMessage"))
                .andRespond(withSuccess("{\"ok\":true,\"result\":{\"message_id\":8}}", MediaType.APPLICATION_JSON));

        List<Long> sentIds = client.sendText("42", "12345 67890");

        assertThat(sentIds).containsExactly(7L, 8L);
        server.verify();
    }

    @Test
    void sendTextRetriesAfterRateLimit() {
        server.expect(requestTo("https://api.telegram.org/bot123:abc/sendMessage"))
                .andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":false,\"error_code\":429,\"description\":\"Too Many Requests\","
                                + "\"parameters\":{\"retry_after\":0}}"));
        server.expect(requestTo("https://api.telegram.org/bot123:abc/sendMessage"))
                .andRespond(withSuccess("{\"ok\":true,\"result\":{\"message_id\":12}}", MediaType.APPLICATION_JSON));

        List<Long> sentIds = client.sendText("42", "Bonjour");

        assertThat(sentIds).containsExactly(12L);
        server.verify();
    }

    @Test
    void sendTextDoesNothingWhenTokenIsMissing() {
        properties.getBot().setToken("");

        assertThat(client.sendText("42", "Bonjour")).isEmpty();
    }

    @Test
    void sendTextFailsAfterNonRetryableClientError() {
        server.expect(requestTo("https://api.telegram.org/bot123:abc/sendMessage"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"ok\":false,\"error_code\":400,\"description\":\"Bad Request\"}"));

        assertThatThrownBy(() -> client.sendText("42", "Bonjour"))
                .isInstanceOf(TelegramApiException.class)
                .hasMessageContaining("HTTP 400");
    }
}
