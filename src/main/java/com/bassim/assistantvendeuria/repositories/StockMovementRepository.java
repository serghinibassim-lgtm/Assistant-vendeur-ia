package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Product;
import com.bassim.assistantvendeuria.entities.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {
    List<StockMovement> findByProduct(Product product);
    List<StockMovement> findByProduct_Id(Long productId);
}