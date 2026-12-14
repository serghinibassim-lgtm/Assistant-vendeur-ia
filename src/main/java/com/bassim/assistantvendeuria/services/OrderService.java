package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.OrderItemRequestDTO;
import com.bassim.assistantvendeuria.dto.OrderItemResponseDTO;
import com.bassim.assistantvendeuria.dto.OrderRequestDTO;
import com.bassim.assistantvendeuria.dto.OrderResponseDTO;
import com.bassim.assistantvendeuria.entities.Order;
import com.bassim.assistantvendeuria.entities.OrderItem;
import com.bassim.assistantvendeuria.entities.Product;
import com.bassim.assistantvendeuria.entities.Stock;
import com.bassim.assistantvendeuria.enums.OrderStatus;
import com.bassim.assistantvendeuria.exception.BusinessException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.CustomerRepository;
import com.bassim.assistantvendeuria.repositories.OrderRepository;
import com.bassim.assistantvendeuria.repositories.ProductRepository;
import com.bassim.assistantvendeuria.repositories.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class OrderService {

    private final OrderRepository orderRepository;
    private final CustomerRepository customerRepository;
    private final ProductRepository productRepository;
    private final StockRepository stockRepository;

    public OrderService(OrderRepository orderRepository, CustomerRepository customerRepository,
                        ProductRepository productRepository, StockRepository stockRepository) {
        this.orderRepository = orderRepository;
        this.customerRepository = customerRepository;
        this.productRepository = productRepository;
        this.stockRepository = stockRepository;
    }

    @Transactional
    public OrderResponseDTO create(OrderRequestDTO dto) {
        var customer = customerRepository.findById(dto.customerId())
                .orElseThrow(() -> new ResourceNotFoundException("Client introuvable : " + dto.customerId()));

        Order order = new Order();
        order.setCustomer(customer);
        order.setOrderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(LocalDateTime.now());

        List<OrderItem> items = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;

        for (OrderItemRequestDTO itemDto : dto.items()) {
            Product product = productRepository.findById(itemDto.productId())
                    .orElseThrow(() -> new ResourceNotFoundException("Produit introuvable : " + itemDto.productId()));
            if (!product.isActive()) {
                throw new BusinessException("Produit inactif : " + product.getId());
            }

            Stock stock = stockRepository.findByProduct(product)
                    .orElseThrow(() -> new ResourceNotFoundException("Stock introuvable pour le produit : " + product.getId()));
            int available = stock.getQuantity() == null ? 0 : stock.getQuantity();
            if (available < itemDto.quantity()) {
                throw new BusinessException("Stock insuffisant pour " + product.getName() + " : disponible " + available);
            }

            // decrement stock
            stock.setQuantity(available - itemDto.quantity());
            stockRepository.save(stock);

            BigDecimal unitPrice = product.getPrice();
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemDto.quantity()));
            total = total.add(subtotal);

            OrderItem item = new OrderItem();
            item.setOrder(order);
            item.setProduct(product);
            item.setQuantity(itemDto.quantity());
            item.setUnitPrice(unitPrice);
            item.setSubtotal(subtotal);
            items.add(item);
        }

        order.setItems(items);
        order.setTotal(total);
        Order saved = orderRepository.save(order);

        return toResponse(saved);
    }

    public OrderResponseDTO findById(Long id) {
        Order o = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + id));
        return toResponse(o);
    }

    public List<OrderResponseDTO> findAll() {
        return orderRepository.findAll().stream().map(this::toResponse).toList();
    }

    public OrderResponseDTO findByOrderNumber(String orderNumber) {
        Order o = orderRepository.findByOrderNumber(orderNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + orderNumber));
        return toResponse(o);
    }

    @Transactional
    public OrderResponseDTO updateStatus(Long id, OrderStatus status) {
        Order o = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + id));
        o.setStatus(status);
        Order saved = orderRepository.save(o);
        return toResponse(saved);
    }

    @Transactional
    public OrderResponseDTO cancel(Long id) {
        Order o = orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Commande introuvable : " + id));
        if (o.getStatus() == OrderStatus.CANCELLED) {
            return toResponse(o);
        }
        // restock
        for (OrderItem item : o.getItems()) {
            Stock stock = stockRepository.findByProduct(item.getProduct()).orElse(null);
            if (stock != null) {
                stock.setQuantity((stock.getQuantity() == null ? 0 : stock.getQuantity()) + item.getQuantity());
                stockRepository.save(stock);
            }
        }
        o.setStatus(OrderStatus.CANCELLED);
        Order saved = orderRepository.save(o);
        return toResponse(saved);
    }

    private OrderResponseDTO toResponse(Order o) {
        List<OrderItemResponseDTO> itemDtos = o.getItems().stream()
                .map(i -> new OrderItemResponseDTO(i.getId(), i.getProduct().getId(), i.getProduct().getName(),
                        i.getQuantity(), i.getUnitPrice(), i.getSubtotal()))
                .toList();
        return new OrderResponseDTO(o.getId(), o.getOrderNumber(), o.getCustomer().getId(), o.getStatus(),
                o.getTotal(), o.getCreatedAt(), itemDtos);
    }
}