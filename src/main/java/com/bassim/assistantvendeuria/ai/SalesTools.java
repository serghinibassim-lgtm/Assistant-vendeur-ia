package com.bassim.assistantvendeuria.ai;

import com.bassim.assistantvendeuria.dto.CategoryResponseDTO;
import com.bassim.assistantvendeuria.dto.MessageResponseDTO;
import com.bassim.assistantvendeuria.dto.OrderItemRequestDTO;
import com.bassim.assistantvendeuria.dto.OrderResponseDTO;
import com.bassim.assistantvendeuria.dto.ProductResponseDTO;
import com.bassim.assistantvendeuria.dto.StockResponseDTO;
import com.bassim.assistantvendeuria.enums.ConversationStatus;
import com.bassim.assistantvendeuria.enums.OrderStatus;
import com.bassim.assistantvendeuria.enums.SenderType;
import com.bassim.assistantvendeuria.exception.BusinessException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.services.AssistantSettingsService;
import com.bassim.assistantvendeuria.services.CategoryService;
import com.bassim.assistantvendeuria.services.ConversationService;
import com.bassim.assistantvendeuria.services.MessageService;
import com.bassim.assistantvendeuria.services.OrderService;
import com.bassim.assistantvendeuria.services.ProductService;
import com.bassim.assistantvendeuria.services.StockService;
import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Outils metier exposes au modele. Une instance est creee pour chaque tour
 * de conversation afin de garantir que le modele ne voit que les donnees du
 * client courant. Les outils appellent exclusivement les services metier.
 */
public class SalesTools {

    private static final int MAX_ORDER_LINES = 10;
    private static final Pattern CONFIRMATION_WORDS = Pattern.compile(
            "(^|\\W)(oui|confirme|confirmer|valide|valider|ok|daccord|d'accord|safi|wakha|na3am|n3am|yes"
                    + "|نعم|اكد|أكد|موافق|تمام|وافق)(\\W|$)",
            Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);

    private final Long conversationId;
    private final Long customerId;
    private final ProductService productService;
    private final StockService stockService;
    private final CategoryService categoryService;
    private final OrderService orderService;
    private final ConversationService conversationService;
    private final MessageService messageService;
    private final PendingOrderService pendingOrderService;
    private final AssistantSettingsService.RuntimeSettings settings;

    /** Trace des appels d'outils du tour courant pour verifier les reponses du modele. */
    private volatile boolean orderConfirmed;
    private volatile boolean orderNumberAuthorized;

    public SalesTools(Long conversationId,
                      Long customerId,
                      ProductService productService,
                      StockService stockService,
                      CategoryService categoryService,
                      OrderService orderService,
                      ConversationService conversationService,
                      MessageService messageService,
                      PendingOrderService pendingOrderService,
                      AssistantSettingsService.RuntimeSettings settings) {
        this.conversationId = conversationId;
        this.customerId = customerId;
        this.productService = productService;
        this.stockService = stockService;
        this.categoryService = categoryService;
        this.orderService = orderService;
        this.conversationService = conversationService;
        this.messageService = messageService;
        this.pendingOrderService = pendingOrderService;
        this.settings = settings;
    }

    @Tool(name = "list_categories", description = "Liste les categories de produits disponibles dans la boutique.")
    public List<CategoryView> listCategories() {
        return categoryService.findAll().stream()
                .map(c -> new CategoryView(c.id(), c.name(), c.description()))
                .toList();
    }

    @Tool(name = "search_products",
            description = "Recherche des produits actifs. La recherche porte sur le nom, la description, "
                    + "le SKU et la categorie. Retourne les produits avec leur prix et leur stock.")
    public List<ProductSummary> searchProducts(
            @ToolParam(description = "Texte recherche : nom, mot-cle, usage ou categorie.", required = false)
            String query,
            @ToolParam(description = "Nom exact ou partiel de la categorie.", required = false)
            String category,
            @ToolParam(description = "Prix maximum du client dans la devise de la boutique.", required = false)
            Double maxPrice) {
        Long categoryId = resolveCategoryId(category);
        if (categoryId != null && categoryId < 0) {
            return List.of();
        }
        BigDecimal max = maxPrice != null ? BigDecimal.valueOf(maxPrice) : null;
        return productService.search(query, categoryId, max).stream()
                .limit(settings.maxSearchResults())
                .map(p -> new ProductSummary(p.id(), p.name(), p.price(), p.categoryName(),
                        stockQuantity(p.id())))
                .toList();
    }

    @Tool(name = "get_product_details",
            description = "Donne tous les details d'un produit : description, prix, categorie et stock.")
    public ProductDetails getProductDetails(
            @ToolParam(description = "Identifiant numerique du produit.") Long productId) {
        try {
            ProductResponseDTO product = productService.findById(productId);
            return new ProductDetails(product.id(), product.sku(), product.name(), product.description(),
                    product.price(), product.categoryName(), product.active(), stockQuantity(product.id()));
        } catch (ResourceNotFoundException ex) {
            return null;
        }
    }

    @Tool(name = "check_stock", description = "Verifie la quantite disponible d'un produit.")
    public StockView checkStock(
            @ToolParam(description = "Identifiant numerique du produit.") Long productId) {
        try {
            StockResponseDTO stock = stockService.getStock(productId);
            int quantity = stock.quantity() == null ? 0 : stock.quantity();
            return new StockView(productId, stock.productName(), quantity, quantity > 0);
        } catch (ResourceNotFoundException ex) {
            return new StockView(productId, null, 0, false);
        }
    }

    @Tool(name = "compare_products",
            description = "Compare plusieurs produits (prix, description, stock) pour aider le client a choisir.")
    public List<ProductDetails> compareProducts(
            @ToolParam(description = "Liste des identifiants des produits a comparer (2 a 5).")
            List<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return List.of();
        }
        List<ProductDetails> details = new ArrayList<>();
        for (Long productId : productIds.stream().distinct().limit(5).toList()) {
            ProductDetails product = getProductDetails(productId);
            if (product != null) {
                details.add(product);
            }
        }
        return details;
    }

    @Tool(name = "prepare_order",
            description = "Prepare un brouillon de commande : verifie les produits, les prix et le stock, "
                    + "puis renvoie un code de confirmation. Aucune commande n'est creee a cette etape.")
    public OrderPreparation prepareOrder(
            @ToolParam(description = "Articles demandes par le client (identifiant produit et quantite).")
            List<OrderLine> items) {
        if (items == null || items.isEmpty()) {
            return OrderPreparation.failure("Aucun article fourni pour preparer la commande.");
        }

        Map<Long, Integer> quantities = new LinkedHashMap<>();
        for (OrderLine line : items) {
            if (line == null || line.productId() == null || line.quantity() <= 0) {
                return OrderPreparation.failure("Chaque article doit avoir un identifiant et une quantite positive.");
            }
            quantities.merge(line.productId(), line.quantity(), Integer::sum);
        }
        if (quantities.size() > MAX_ORDER_LINES) {
            return OrderPreparation.failure("Une commande est limitee a " + MAX_ORDER_LINES + " articles differents.");
        }

        List<PendingOrderService.PendingOrderLine> lines = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        for (Map.Entry<Long, Integer> entry : quantities.entrySet()) {
            ProductResponseDTO product;
            try {
                product = productService.findById(entry.getKey());
            } catch (ResourceNotFoundException ex) {
                return OrderPreparation.failure("Produit introuvable : " + entry.getKey());
            }
            if (!product.active()) {
                return OrderPreparation.failure("Le produit " + product.name() + " n'est plus disponible.");
            }
            int quantity = entry.getValue();
            int available = stockQuantity(product.id());
            if (available < quantity) {
                return OrderPreparation.failure("Stock insuffisant pour " + product.name()
                        + " : disponible " + available + ", demande " + quantity + ".");
            }
            BigDecimal unitPrice = product.price();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(quantity));
            total = total.add(subtotal);
            lines.add(new PendingOrderService.PendingOrderLine(
                    product.id(), product.name(), quantity, unitPrice, subtotal));
        }

        PendingOrderService.PendingOrder draft =
                pendingOrderService.create(conversationId, customerId, lines, total);
        return OrderPreparation.success(draft, lines);
    }

    @Tool(name = "confirm_order",
            description = "Cree la commande apres confirmation explicite du client. "
                    + "Ne doit etre appele que lorsque le dernier message du client confirme la commande.")
    public OrderConfirmation confirmOrder(
            @ToolParam(description = "Code de confirmation renvoye par prepare_order.", required = false)
            String confirmationCode) {
        if (!customerExplicitlyConfirmed(confirmationCode)) {
            return OrderConfirmation.failure(
                    "Le client n'a pas encore confirme explicitement. Demande-lui de repondre oui pour confirmer.");
        }

        PendingOrderService.PendingOrder draft = pendingOrderService
                .consume(conversationId, confirmationCode)
                .orElse(null);
        if (draft == null) {
            return OrderConfirmation.failure(
                    "Aucune commande en attente valide (code incorrect ou brouillon expire). "
                            + "Utilise prepare_order pour recommencer.");
        }

        List<OrderItemRequestDTO> items = draft.lines().stream()
                .map(line -> new OrderItemRequestDTO(line.productId(), line.quantity()))
                .toList();
        try {
            OrderResponseDTO order = orderService.create(
                    new com.bassim.assistantvendeuria.dto.OrderRequestDTO(draft.customerId(), items));
            OrderConfirmation confirmation = OrderConfirmation.success(order);
            orderConfirmed = true;
            orderNumberAuthorized = true;
            return confirmation;
        } catch (BusinessException | ResourceNotFoundException ex) {
            return OrderConfirmation.failure("La commande n'a pas pu etre creee : " + ex.getMessage());
        }
    }

    @Tool(name = "cancel_order_draft", description = "Annule le brouillon de commande en cours pour ce client.")
    public ToolResult cancelOrderDraft() {
        pendingOrderService.cancel(conversationId);
        return new ToolResult(true, "Le brouillon de commande a ete annule.");
    }

    @Tool(name = "get_order_status", description = "Retourne le statut et le contenu d'une commande du client.")
    public OrderStatusView getOrderStatus(
            @ToolParam(description = "Numero de commande, par exemple ORD-AB12CD34.")
            String orderNumber) {
        try {
            OrderResponseDTO order = orderService.findByOrderNumber(orderNumber);
            if (!customerId.equals(order.customerId())) {
                return null;
            }
            orderNumberAuthorized = true;
            return new OrderStatusView(order.orderNumber(), order.status(), order.total(),
                    order.createdAt(), order.items().stream()
                            .map(i -> new OrderLineView(i.productId(), i.productName(), i.quantity(),
                                    i.unitPrice(), i.subtotal()))
                            .toList());
        } catch (ResourceNotFoundException ex) {
            return null;
        }
    }

    @Tool(name = "request_human_agent",
            description = "Transfere la conversation a un vendeur humain. "
                    + "Utilise cet outil si le client le demande ou si la demande depasse tes capacites.")
    public ToolResult requestHumanAgent(
            @ToolParam(description = "Raison courte du transfert.", required = false) String reason) {
        try {
            conversationService.updateStatus(conversationId, ConversationStatus.WAITING_AGENT);
            String suffix = StringUtils.hasText(reason) ? " Raison : " + reason.trim() : "";
            return new ToolResult(true,
                    "La conversation est transmise a un vendeur humain." + suffix);
        } catch (BusinessException | ResourceNotFoundException ex) {
            return new ToolResult(false, "Transfert impossible : " + ex.getMessage());
        }
    }

    /** Vrai si confirm_order a reellement cree une commande pendant ce tour. */
    public boolean isOrderConfirmed() {
        return orderConfirmed;
    }

    /** Vrai si un numero de commande provient d'un outil (confirmation ou suivi). */
    public boolean isOrderNumberAuthorized() {
        return orderNumberAuthorized;
    }

    private int stockQuantity(Long productId) {
        try {
            StockResponseDTO stock = stockService.getStock(productId);
            return stock.quantity() == null ? 0 : stock.quantity();
        } catch (ResourceNotFoundException ex) {
            return 0;
        }
    }

    private Long resolveCategoryId(String category) {
        if (!StringUtils.hasText(category)) {
            return null;
        }
        String wanted = normalize(category.trim());
        return categoryService.findAll().stream()
                .filter(c -> normalize(c.name()).equals(wanted) || normalize(c.name()).contains(wanted))
                .map(CategoryResponseDTO::id)
                .findFirst()
                .orElse(-1L);
    }

    private boolean customerExplicitlyConfirmed(String confirmationCode) {
        List<MessageResponseDTO> history = messageService.findByConversationId(conversationId);
        String lastCustomerMessage = null;
        for (MessageResponseDTO message : history) {
            if (message.senderType() == SenderType.CUSTOMER) {
                lastCustomerMessage = message.content();
            }
        }
        if (!StringUtils.hasText(lastCustomerMessage)) {
            return false;
        }
        String normalized = normalize(lastCustomerMessage);
        if (StringUtils.hasText(confirmationCode)
                && normalized.contains(confirmationCode.trim())) {
            return true;
        }
        return CONFIRMATION_WORDS.matcher(normalized).find();
    }

    private String normalize(String value) {
        String withoutAccents = Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "");
        return withoutAccents.toLowerCase(Locale.ROOT);
    }

    public record CategoryView(Long id, String name, String description) {
    }

    public record ProductSummary(Long id, String name, BigDecimal price, String category, Integer stock) {
    }

    public record ProductDetails(Long id, String sku, String name, String description, BigDecimal price,
                                 String category, boolean active, Integer stock) {
    }

    public record StockView(Long productId, String productName, Integer quantity, boolean available) {
    }

    public record OrderLine(Long productId, int quantity) {
    }

    public record OrderPreparation(boolean success, String confirmationCode,
                                   List<PendingOrderService.PendingOrderLine> items,
                                   BigDecimal total, String message) {

        static OrderPreparation failure(String message) {
            return new OrderPreparation(false, null, List.of(), BigDecimal.ZERO, message);
        }

        static OrderPreparation success(PendingOrderService.PendingOrder draft,
                                        List<PendingOrderService.PendingOrderLine> items) {
            return new OrderPreparation(true, draft.confirmationCode(), items, draft.total(),
                    "Brouillon de commande prepare. Le client doit confirmer explicitement avant la creation "
                            + "definitive. Code de confirmation : " + draft.confirmationCode() + ".");
        }
    }

    public record OrderConfirmation(boolean success, String orderNumber, OrderStatus status,
                                    BigDecimal total, String message) {

        static OrderConfirmation failure(String message) {
            return new OrderConfirmation(false, null, null, BigDecimal.ZERO, message);
        }

        static OrderConfirmation success(OrderResponseDTO order) {
            return new OrderConfirmation(true, order.orderNumber(), order.status(), order.total(),
                    "Commande creee : " + order.orderNumber() + ", statut " + order.status()
                            + ", total " + order.total() + ".");
        }
    }

    public record OrderStatusView(String orderNumber, OrderStatus status, BigDecimal total,
                                  LocalDateTime createdAt, List<OrderLineView> items) {
    }

    public record OrderLineView(Long productId, String productName, Integer quantity,
                                BigDecimal unitPrice, BigDecimal subtotal) {
    }

    public record ToolResult(boolean success, String message) {
    }
}
