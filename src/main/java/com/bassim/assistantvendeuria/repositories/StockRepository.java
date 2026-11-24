package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Product;
import com.bassim.assistantvendeuria.entities.Stock;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface StockRepository extends JpaRepository<Stock, Long> {
    Optional<Stock> findByProduct(Product product);
    Optional<Stock> findByProduct_Id(Long productId);
}