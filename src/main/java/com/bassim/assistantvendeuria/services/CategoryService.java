package com.bassim.assistantvendeuria.services;

import com.bassim.assistantvendeuria.dto.CategoryRequestDTO;
import com.bassim.assistantvendeuria.dto.CategoryResponseDTO;
import com.bassim.assistantvendeuria.entities.Category;
import com.bassim.assistantvendeuria.exception.ResourceNotFoundException;
import com.bassim.assistantvendeuria.repositories.CategoryRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository repository;

    public CategoryService(CategoryRepository repository) {
        this.repository = repository;
    }

    public CategoryResponseDTO create(CategoryRequestDTO dto) {
        Category c = new Category();
        c.setName(dto.name());
        c.setDescription(dto.description());
        Category saved = repository.save(c);
        return new CategoryResponseDTO(saved.getId(), saved.getName(), saved.getDescription());
    }

    public List<CategoryResponseDTO> findAll() {
        return repository.findAll().stream()
                .map(c -> new CategoryResponseDTO(c.getId(), c.getName(), c.getDescription()))
                .toList();
    }

    public CategoryResponseDTO findById(Long id) {
        Category c = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categorie introuvable : " + id));
        return new CategoryResponseDTO(c.getId(), c.getName(), c.getDescription());
    }

    public CategoryResponseDTO update(Long id, CategoryRequestDTO dto) {
        Category c = repository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Categorie introuvable : " + id));
        c.setName(dto.name());
        c.setDescription(dto.description());
        Category saved = repository.save(c);
        return new CategoryResponseDTO(saved.getId(), saved.getName(), saved.getDescription());
    }

    public void delete(Long id) {
        if (!repository.existsById(id)) {
            throw new ResourceNotFoundException("Categorie introuvable : " + id);
        }
        repository.deleteById(id);
    }
}