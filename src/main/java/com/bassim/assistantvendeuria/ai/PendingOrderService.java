package com.bassim.assistantvendeuria.ai;

import com.bassim.assistantvendeuria.services.AssistantSettingsService;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Conserve les brouillons de commande en attente de confirmation client.
 *
 * Le stockage est volontairement en memoire : un brouillon non confirme
 * expire et doit etre re-prepare apres un redemarrage. La commande definitive
 * n'est creee qu'apres confirmation explicite du client (voir SalesTools).
 */
@Service
public class PendingOrderService {

    private final AssistantSettingsService settingsService;
    private final Map<Long, PendingOrder> pendingByConversation = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();

    public PendingOrderService(AssistantSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    public PendingOrder create(Long conversationId, Long customerId,
                               List<PendingOrderLine> lines, BigDecimal total) {
        String code = String.format("%06d", random.nextInt(1_000_000));
        PendingOrder order = new PendingOrder(
                code,
                conversationId,
                customerId,
                List.copyOf(lines),
                total,
                LocalDateTime.now().plusMinutes(settingsService.current().pendingOrderTtlMinutes())
        );
        pendingByConversation.put(conversationId, order);
        return order;
    }

    public Optional<PendingOrder> find(Long conversationId) {
        PendingOrder order = pendingByConversation.get(conversationId);
        if (order == null) {
            return Optional.empty();
        }
        if (isExpired(order)) {
            pendingByConversation.remove(conversationId);
            return Optional.empty();
        }
        return Optional.of(order);
    }

    /**
     * Valide puis supprime le brouillon. Le code fourni doit correspondre.
     */
    public Optional<PendingOrder> consume(Long conversationId, String confirmationCode) {
        PendingOrder order = pendingByConversation.get(conversationId);
        if (order == null) {
            return Optional.empty();
        }
        if (isExpired(order)) {
            pendingByConversation.remove(conversationId);
            return Optional.empty();
        }
        if (StringUtils.hasText(confirmationCode)
                && !order.confirmationCode().equals(confirmationCode.trim())) {
            return Optional.empty();
        }
        pendingByConversation.remove(conversationId);
        return Optional.of(order);
    }

    public void cancel(Long conversationId) {
        pendingByConversation.remove(conversationId);
    }

    private boolean isExpired(PendingOrder order) {
        return order.expiresAt().isBefore(LocalDateTime.now());
    }

    public record PendingOrder(
            String confirmationCode,
            Long conversationId,
            Long customerId,
            List<PendingOrderLine> lines,
            BigDecimal total,
            LocalDateTime expiresAt
    ) {
    }

    public record PendingOrderLine(
            Long productId,
            String productName,
            int quantity,
            BigDecimal unitPrice,
            BigDecimal subtotal
    ) {
    }
}
