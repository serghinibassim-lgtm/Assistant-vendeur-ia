package com.bassim.assistantvendeuria.ai;

import com.bassim.assistantvendeuria.dto.MessageResponseDTO;
import com.bassim.assistantvendeuria.dto.OrderItemResponseDTO;
import com.bassim.assistantvendeuria.dto.OrderResponseDTO;
import com.bassim.assistantvendeuria.dto.ProductResponseDTO;
import com.bassim.assistantvendeuria.dto.StockResponseDTO;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.MessageType;
import com.bassim.assistantvendeuria.enums.OrderStatus;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.services.AssistantSettingsService;
import com.bassim.assistantvendeuria.services.CategoryService;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.MessageService;
import com.bassim.assistantvendeuria.services.OrderService;
import com.bassim.assistantvendeuria.services.ProductService;
import com.bassim.assistantvendeuria.services.StockService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SalesToolsTest {

    private static final Long CONVERSATION_ID = 9L;
    private static final Long CUSTOMER_ID = 7L;

    @Mock
    private ProductService productService;

    @Mock
    private StockService stockService;

    @Mock
    private CategoryService categoryService;

    @Mock
    private OrderService orderService;

    @Mock
    private ConversationService conversationService;

    @Mock
    private MessageService messageService;

    @Mock
    private AssistantSettingsService settingsService;

    private PendingOrderService pendingOrderService;
    private SalesTools tools;

    @BeforeEach
    void setUp() {
        AssistantSettingsService.RuntimeSettings settings =
                new AssistantSettingsService.RuntimeSettings(true, "prompt", "fallback", 20, 8, 30);
        lenient().when(settingsService.current()).thenReturn(settings);
        pendingOrderService = new PendingOrderService(settingsService);
        tools = new SalesTools(CONVERSATION_ID, CUSTOMER_ID, productService, stockService, categoryService,
                orderService, conversationService, messageService, pendingOrderService, settings);
    }

    @Test
    void searchProductsReturnsPriceAndStock() {
        when(productService.search(eq("iphone"), isNull(), any(BigDecimal.class)))
                .thenReturn(List.of(product(1L, "iPhone 15", "249900.00")));
        when(stockService.getStock(1L)).thenReturn(stock(1L, "iPhone 15", 4));

        List<SalesTools.ProductSummary> results =
                tools.searchProducts("iphone", null, 300000d);

        assertThat(results).hasSize(1);
        assertThat(results.get(0).id()).isEqualTo(1L);
        assertThat(results.get(0).stock()).isEqualTo(4);
    }

    @Test
    void unknownCategoryReturnsNoProducts() {
        when(categoryService.findAll()).thenReturn(List.of());

        assertThat(tools.searchProducts(null, "Inconnue", null)).isEmpty();
    }

    @Test
    void prepareOrderComputesTotalFromBackendPricesAndStoresDraft() {
        when(productService.findById(1L)).thenReturn(product(1L, "iPhone 15", "100.00"));
        when(stockService.getStock(1L)).thenReturn(stock(1L, "iPhone 15", 5));

        SalesTools.OrderPreparation preparation = tools.prepareOrder(
                List.of(new SalesTools.OrderLine(1L, 2)));

        assertThat(preparation.success()).isTrue();
        assertThat(preparation.total()).isEqualByComparingTo("200.00");
        assertThat(preparation.confirmationCode()).hasSize(6);
        assertThat(pendingOrderService.find(CONVERSATION_ID)).isPresent();
    }

    @Test
    void prepareOrderRejectsInsufficientStock() {
        when(productService.findById(1L)).thenReturn(product(1L, "iPhone 15", "100.00"));
        when(stockService.getStock(1L)).thenReturn(stock(1L, "iPhone 15", 1));

        SalesTools.OrderPreparation preparation = tools.prepareOrder(
                List.of(new SalesTools.OrderLine(1L, 2)));

        assertThat(preparation.success()).isFalse();
        assertThat(preparation.message()).contains("Stock insuffisant");
        assertThat(pendingOrderService.find(CONVERSATION_ID)).isEmpty();
    }

    @Test
    void confirmOrderRequiresExplicitCustomerConfirmation() {
        prepareDraft();
        when(messageService.findByConversationId(CONVERSATION_ID))
                .thenReturn(List.of(customerMessage("Je veux commander un iPhone")));

        SalesTools.OrderConfirmation confirmation = tools.confirmOrder(null);

        assertThat(confirmation.success()).isFalse();
        assertThat(confirmation.message()).contains("confirme");
        verify(orderService, never()).create(any());
        assertThat(pendingOrderService.find(CONVERSATION_ID)).isPresent();
    }

    @Test
    void confirmOrderCreatesOrderAfterExplicitConfirmation() {
        prepareDraft();
        when(messageService.findByConversationId(CONVERSATION_ID))
                .thenReturn(List.of(customerMessage("Oui, je confirme")));
        when(orderService.create(any())).thenReturn(order());

        SalesTools.OrderConfirmation confirmation = tools.confirmOrder(null);

        assertThat(confirmation.success()).isTrue();
        assertThat(confirmation.orderNumber()).isEqualTo("ORD-DEMO-001");
        verify(orderService).create(any());
        assertThat(pendingOrderService.find(CONVERSATION_ID)).isEmpty();
    }

    @Test
    void confirmOrderAcceptsCorrectConfirmationCode() {
        SalesTools.OrderPreparation preparation = prepareDraft();
        when(messageService.findByConversationId(CONVERSATION_ID))
                .thenReturn(List.of(customerMessage("code " + preparation.confirmationCode())));
        when(orderService.create(any())).thenReturn(order());

        SalesTools.OrderConfirmation confirmation =
                tools.confirmOrder(preparation.confirmationCode());

        assertThat(confirmation.success()).isTrue();
    }

    @Test
    void getOrderStatusHidesOrdersFromOtherCustomers() {
        when(orderService.findByOrderNumber("ORD-OTHER")).thenReturn(new OrderResponseDTO(
                2L, "ORD-OTHER", 99L, OrderStatus.CONFIRMED, new BigDecimal("100.00"),
                LocalDateTime.now(), List.of()));

        assertThat(tools.getOrderStatus("ORD-OTHER")).isNull();
    }

    @Test
    void requestHumanAgentMovesConversationToWaitingAgent() {
        SalesTools.ToolResult result = tools.requestHumanAgent("Le client demande un humain");

        assertThat(result.success()).isTrue();
        verify(conversationService).updateStatus(CONVERSATION_ID, ConversationStatus.WAITING_AGENT);
    }

    private SalesTools.OrderPreparation prepareDraft() {
        when(productService.findById(1L)).thenReturn(product(1L, "iPhone 15", "100.00"));
        when(stockService.getStock(1L)).thenReturn(stock(1L, "iPhone 15", 5));
        return tools.prepareOrder(List.of(new SalesTools.OrderLine(1L, 2)));
    }

    private ProductResponseDTO product(Long id, String name, String price) {
        return new ProductResponseDTO(id, "SKU-" + id, name, "Description", new BigDecimal(price),
                true, 1L, "Telephonie");
    }

    private StockResponseDTO stock(Long productId, String name, int quantity) {
        return new StockResponseDTO(1L, productId, name, quantity, 1);
    }

    private MessageResponseDTO customerMessage(String content) {
        return new MessageResponseDTO(1L, CONVERSATION_ID, SenderType.CUSTOMER, MessageType.TEXT,
                content, null, null, null, LocalDateTime.now());
    }

    private OrderResponseDTO order() {
        return new OrderResponseDTO(1L, "ORD-DEMO-001", CUSTOMER_ID, OrderStatus.PENDING,
                new BigDecimal("200.00"), LocalDateTime.now(),
                List.of(new OrderItemResponseDTO(1L, 1L, "iPhone 15", 2,
                        new BigDecimal("100.00"), new BigDecimal("200.00"))));
    }
}
