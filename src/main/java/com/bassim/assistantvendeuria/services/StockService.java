package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.StockMovementRequestDTO;
import com.bassim.assistantvendeuria.dto.StockResponseDTO;
import com.bassim.assistantvendeuria.entities.Product;
import com.bassim.assistantvendeuria.entities.Stock;
import com.bassim.assistantvendeuria.entities.StockMovement;
import com.bassim.assistantvendeuria.enums.MovementType;
import com.bassim.assistantvendeuria.exception.BusinessException;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.ProductRepository;
import com.bassim.assistantvendeuria.repositories.StockMovementRepository;
import com.bassim.assistantvendeuria.repositories.StockRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class StockService {

    private final StockRepository stockRepository;
    private final StockMovementRepository movementRepository;
    private final ProductRepository productRepository;

    public StockService(StockRepository stockRepository, StockMovementRepository movementRepository, ProductRepository productRepository) {
        this.stockRepository = stockRepository;
        this.movementRepository = movementRepository;
        this.productRepository = productRepository;
    }

    public List<StockResponseDTO> findAll() {
        return stockRepository.findAll().stream()
                .map(this::toResponse)
                .toList();
    }

    public StockResponseDTO getStock(Long productId) {
        Stock s = stockRepository.findByProduct_Id(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Stock introuvable pour le produit : " + productId));
        return toResponse(s);
    }

    @Transactional
    public StockResponseDTO move(Long productId, StockMovementRequestDTO dto) {
        Product product = productRepository.findById(productId)
                .orElseThrow(() -> new ResourceNotFoundException("Produit introuvable : " + productId));

        Stock stock = stockRepository.findByProduct(product)
                .orElseGet(() -> {
                    Stock s = new Stock();
                    s.setProduct(product);
                    s.setQuantity(0);
                    s.setMinimumQuantity(0);
                    return stockRepository.save(s);
                });

        int current = stock.getQuantity() == null ? 0 : stock.getQuantity();
        int qty = dto.quantity();

        switch (dto.type()) {
            case IN -> stock.setQuantity(current + qty);
            case OUT -> {
                if (current < qty) {
                    throw new BusinessException("Stock insuffisant : disponible " + current + ", demande " + qty);
                }
                stock.setQuantity(current - qty);
            }
            case ADJUSTMENT -> stock.setQuantity(qty);
        }

        Stock saved = stockRepository.save(stock);

        StockMovement m = new StockMovement();
        m.setProduct(product);
        m.setType(dto.type());
        m.setQuantity(qty);
        m.setReason(dto.reason());
        movementRepository.save(m);

        return toResponse(saved);
    }

    public List<StockMovement> movements(Long productId) {
        return movementRepository.findByProduct_Id(productId);
    }

    public boolean hasEnough(Long productId, int quantity) {
        return stockRepository.findByProduct_Id(productId)
                .map(s -> (s.getQuantity() == null ? 0 : s.getQuantity()) >= quantity)
                .orElse(false);
    }

    private StockResponseDTO toResponse(Stock s) {
        return new StockResponseDTO(s.getId(), s.getProduct().getId(), s.getProduct().getName(), s.getQuantity(), s.getMinimumQuantity());
    }
}