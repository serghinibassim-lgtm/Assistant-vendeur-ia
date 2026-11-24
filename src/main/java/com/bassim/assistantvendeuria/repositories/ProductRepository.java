package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Product;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {
    List<Product> findByNameContainingIgnoreCase(String name);
    List<Product> findByCategory_Id(Long categoryId);
    List<Product> findByPriceBetween(java.math.BigDecimal min, java.math.BigDecimal max);
    List<Product> findByActiveTrue();
}