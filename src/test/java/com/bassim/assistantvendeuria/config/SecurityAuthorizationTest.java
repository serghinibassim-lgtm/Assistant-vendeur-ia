package com.bassim.assistantvendeuria.config;

import com.bassim.assistantvendeuria.dto.AssistantSettingsDTO;
import com.bassim.assistantvendeuria.dto.UserResponseDTO;
import com.bassim.assistantvendeuria.security.CustomAuthenticationEntryPoint;
import com.bassim.assistantvendeuria.services.AssistantSettingsService;
import com.bassim.assistantvendeuria.services.AuthService;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.CustomUserDetailsService;
import com.bassim.assistantvendeuria.services.MessageService;
import com.bassim.assistantvendeuria.services.ProductService;
import com.bassim.assistantvendeuria.services.UserServices;
import com.bassim.assistantvendeuria.telegram.TelegramApiException;
import com.bassim.assistantvendeuria.telegram.TelegramProperties;
import com.bassim.assistantvendeuria.telegram.TelegramUpdateService;
import com.bassim.assistantvendeuria.telegram.TelegramWebhookController;
import com.bassim.assistantvendeuria.telegram.dto.TelegramUpdate;
import com.bassim.assistantvendeuria.web.AssistantSettingsController;
import com.bassim.assistantvendeuria.web.AuthController;
import com.bassim.assistantvendeuria.web.ConversationController;
import com.bassim.assistantvendeuria.web.ProductController;
import com.bassim.assistantvendeuria.web.UsersController;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {ProductController.class, UsersController.class, ConversationController.class,
        TelegramWebhookController.class, AssistantSettingsController.class, AuthController.class})
@Import({SecurityConfig.class, JwtConfig.class, CustomAuthenticationEntryPoint.class, TelegramProperties.class})
@TestPropertySource(properties = {
        "app.jwt.secret=MDEyMzQ1Njc4OWFiY2RlZjAxMjM0NTY3ODlhYmNkZWY=",
        "app.jwt.expiration=3600000",
        "telegram.webhook.secret=test-secret"
})
class SecurityAuthorizationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @MockitoBean
    private ProductService productService;

    @MockitoBean
    private UserServices userServices;

    @MockitoBean
    private ConversationService conversationService;

    @MockitoBean
    private MessageService messageService;

    @MockitoBean
    private TelegramUpdateService telegramUpdateService;

    @MockitoBean
    private AssistantSettingsService assistantSettingsService;

    @MockitoBean
    private AuthService authService;

    @MockitoBean
    private CustomUserDetailsService customUserDetailsService;

    @MockitoBean
    private PasswordEncoder passwordEncoder;

    private String token(String... roles) {
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("test@assistant-vendeur.com")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(3600))
                .claim("roles", List.of(roles))
                .build();
        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    @Test
    void productListWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void productListWithUserRoleReturns403() throws Exception {
        mockMvc.perform(get("/products")
                        .header("Authorization", "Bearer " + token("ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void productListWithSellerRoleReturns200() throws Exception {
        mockMvc.perform(get("/products")
                        .header("Authorization", "Bearer " + token("ROLE_SELLER")))
                .andExpect(status().isOk());
    }

    @Test
    void productListWithAdminRoleReturns200() throws Exception {
        mockMvc.perform(get("/products")
                        .header("Authorization", "Bearer " + token("ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void createProductWithSellerRoleReturns403() throws Exception {
        mockMvc.perform(post("/products")
                        .with(csrf())
                        .header("Authorization", "Bearer " + token("ROLE_SELLER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"SKU-1","name":"Produit test","description":"desc","price":10.00,"categoryId":1,"active":true}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void createProductWithAdminRoleReturns201() throws Exception {
        mockMvc.perform(post("/products")
                        .with(csrf())
                        .header("Authorization", "Bearer " + token("ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"sku":"SKU-1","name":"Produit test","description":"desc","price":10.00,"categoryId":1,"active":true}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void usersEndpointWithSellerRoleReturns403() throws Exception {
        mockMvc.perform(get("/users/123")
                        .header("Authorization", "Bearer " + token("ROLE_SELLER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void usersEndpointWithAdminRoleReturns200() throws Exception {
        mockMvc.perform(get("/users/123")
                        .header("Authorization", "Bearer " + token("ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void conversationsWithSellerRoleReturns200() throws Exception {
        mockMvc.perform(get("/conversations")
                        .header("Authorization", "Bearer " + token("ROLE_SELLER")))
                .andExpect(status().isOk());
    }

    @Test
    void conversationsWithUserRoleReturns403() throws Exception {
        mockMvc.perform(get("/conversations")
                        .header("Authorization", "Bearer " + token("ROLE_USER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void conversationMessagesWithSellerRoleReturns200() throws Exception {
        mockMvc.perform(get("/conversations/1/messages")
                        .header("Authorization", "Bearer " + token("ROLE_SELLER")))
                .andExpect(status().isOk());
    }

    @Test
    void assistantSettingsGetWithSellerRoleReturns200() throws Exception {
        mockMvc.perform(get("/settings/assistant")
                        .header("Authorization", "Bearer " + token("ROLE_SELLER")))
                .andExpect(status().isOk());
    }

    @Test
    void assistantSettingsPutWithSellerRoleReturns403() throws Exception {
        mockMvc.perform(put("/settings/assistant")
                        .with(csrf())
                        .header("Authorization", "Bearer " + token("ROLE_SELLER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enabled":true,"systemPrompt":"Prompt","fallbackMessage":"Fallback","historyLimit":20,"maxSearchResults":8,"pendingOrderTtlMinutes":30}
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void assistantSettingsPutWithAdminRoleReturns200() throws Exception {
        when(assistantSettingsService.update(any())).thenReturn(new AssistantSettingsDTO(
                true, "Prompt", "Fallback", 20, 8, 30));

        mockMvc.perform(put("/settings/assistant")
                        .with(csrf())
                        .header("Authorization", "Bearer " + token("ROLE_ADMIN"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"enabled":true,"systemPrompt":"Prompt","fallbackMessage":"Fallback","historyLimit":20,"maxSearchResults":8,"pendingOrderTtlMinutes":30}
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void authMeWithoutTokenReturns401() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void authMeWithTokenReturns200() throws Exception {
        when(userServices.getUserByEmail("test@assistant-vendeur.com")).thenReturn(new UserResponseDTO(
                "user-1", "Test", "User", "test@assistant-vendeur.com", java.util.Set.of("ROLE_SELLER")));

        mockMvc.perform(get("/api/auth/me")
                        .header("Authorization", "Bearer " + token("ROLE_SELLER")))
                .andExpect(status().isOk());
    }

    @Test
    void telegramWebhookWithoutSecretReturns403() throws Exception {
        mockMvc.perform(post("/api/telegram/webhook")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"update_id\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void telegramWebhookWithInvalidSecretReturns403() throws Exception {
        mockMvc.perform(post("/api/telegram/webhook")
                        .header(TelegramWebhookController.SECRET_HEADER, "wrong-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"update_id\":1}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void telegramWebhookWithValidSecretReturns200() throws Exception {
        mockMvc.perform(post("/api/telegram/webhook")
                        .header(TelegramWebhookController.SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"update_id\":1}"))
                .andExpect(status().isOk());

        verify(telegramUpdateService).handle(any());
    }

    @Test
    void telegramWebhookReturns200WhenReplySendingFails() throws Exception {
        doThrow(new TelegramApiException("Echec Telegram (sendMessage) : HTTP 400"))
                .when(telegramUpdateService).handle(any());

        mockMvc.perform(post("/api/telegram/webhook")
                        .header(TelegramWebhookController.SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"update_id\":1}"))
                .andExpect(status().isOk());
    }

    @Test
    void telegramWebhookParsesNestedMessagePayload() throws Exception {
        String payload = """
                {
                  "update_id": 1000,
                  "message": {
                    "message_id": 10,
                    "date": 1700000000,
                    "from": {"id": 123456, "is_bot": false, "first_name": "Test", "username": "test"},
                    "chat": {"id": 123456, "type": "private", "first_name": "Test", "username": "test"},
                    "text": "/start"
                  }
                }
                """;

        mockMvc.perform(post("/api/telegram/webhook")
                        .header(TelegramWebhookController.SECRET_HEADER, "test-secret")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(payload))
                .andExpect(status().isOk());

        ArgumentCaptor<TelegramUpdate> captor = ArgumentCaptor.forClass(TelegramUpdate.class);
        verify(telegramUpdateService).handle(captor.capture());
        assertThat(captor.getValue().updateId()).isEqualTo(1000L);
        assertThat(captor.getValue().message().messageId()).isEqualTo(10L);
        assertThat(captor.getValue().message().chat().id()).isEqualTo(123456L);
        assertThat(captor.getValue().message().text()).isEqualTo("/start");
    }
}
