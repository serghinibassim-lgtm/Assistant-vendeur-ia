package com.bassim.assistantvendeuria.repositories;

import com.bassim.assistantvendeuria.entities.Category;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CategoryRepository extends JpaRepository<Category, Long> {
}