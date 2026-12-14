package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.ProductRequestDTO;
import com.bassim.assistantvendeuria.dto.ProductResponseDTO;
import com.bassim.assistantvendeuria.entities.Category;
import com.bassim.assistantvendeuria.entities.Product;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.CategoryRepository;
import com.bassim.assistantvendeuria.repositories.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
public class ProductService {

    private final ProductRepository productRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(ProductRepository productRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.categoryRepository = categoryRepository;
    }

    public ProductResponseDTO create(ProductRequestDTO dto) {
        Product p = new Product();
        p.setSku(dto.sku());
        p.setName(dto.name());
        p.setDescription(dto.description());
        p.setPrice(dto.price());
        p.setActive(dto.active());
        if (dto.categoryId() != null) {
            Category c = categoryRepository.findById(dto.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Categorie introuvable : " + dto.categoryId()));
            p.setCategory(c);
        }
        Product saved = productRepository.save(p);
        return toResponse(saved);
    }

    public List<ProductResponseDTO> findAll() {
        return productRepository.findAll().stream().map(this::toResponse).toList();
    }

    public List<ProductResponseDTO> searchByName(String name) {
        return productRepository.findByNameContainingIgnoreCase(name).stream().map(this::toResponse).toList();
    }

    public List<ProductResponseDTO> findByCategory(Long categoryId) {
        return productRepository.findByCategory_Id(categoryId).stream().map(this::toResponse).toList();
    }

    /**
     * Recherche utilisee par l'assistant IA : produits actifs uniquement,
     * filtres optionnels par texte, categorie et prix maximum.
     */
    public List<ProductResponseDTO> search(String query, Long categoryId, BigDecimal maxPrice) {
        String text = StringUtils.hasText(query) ? query.trim().toLowerCase(Locale.ROOT) : "";
        return productRepository.findAll().stream()
                .filter(Product::isActive)
                .filter(p -> categoryId == null || (p.getCategory() != null
                        && categoryId.equals(p.getCategory().getId())))
                .filter(p -> text.isEmpty()
                        || contains(p.getName(), text)
                        || contains(p.getDescription(), text)
                        || contains(p.getSku(), text)
                        || (p.getCategory() != null && contains(p.getCategory().getName(), text)))
                .filter(p -> maxPrice == null || (p.getPrice() != null
                        && p.getPrice().compareTo(maxPrice) <= 0))
                .sorted(Comparator.comparing(Product::getPrice,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .map(this::toResponse)
                .toList();
    }

    private boolean contains(String value, String text) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(text);
    }

    public ProductResponseDTO findById(Long id) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produit introuvable : " + id));
        return toResponse(p);
    }

    public ProductResponseDTO update(Long id, ProductRequestDTO dto) {
        Product p = productRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Produit introuvable : " + id));
        p.setSku(dto.sku());
        p.setName(dto.name());
        p.setDescription(dto.description());
        p.setPrice(dto.price());
        p.setActive(dto.active());
        if (dto.categoryId() != null) {
            Category c = categoryRepository.findById(dto.categoryId())
                    .orElseThrow(() -> new ResourceNotFoundException("Categorie introuvable : " + dto.categoryId()));
            p.setCategory(c);
        } else {
            p.setCategory(null);
        }
        Product saved = productRepository.save(p);
        return toResponse(saved);
    }

    public void delete(Long id) {
        if (!productRepository.existsById(id)) {
            throw new ResourceNotFoundException("Produit introuvable : " + id);
        }
        productRepository.deleteById(id);
    }

    private ProductResponseDTO toResponse(Product p) {
        Long catId = p.getCategory() != null ? p.getCategory().getId() : null;
        String catName = p.getCategory() != null ? p.getCategory().getName() : null;
        return new ProductResponseDTO(p.getId(), p.getSku(), p.getName(), p.getDescription(), p.getPrice(), p.isActive(), catId, catName);
    }
}