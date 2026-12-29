package com.bassim.assistantvendeuria.web;

import com.bassim.assistantvendeuria.dto.StockMovementRequestDTO;
import com.bassim.assistantvendeuria.dto.StockResponseDTO;
import com.bassim.assistantvendeuria.entities.StockMovement;
import com.bassim.assistantvendeuria.services.StockService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/stock")
public class StockController {

    private final StockService service;

    public StockController(StockService service) {
        this.service = service;
    }

    @GetMapping
    public ResponseEntity<List<StockResponseDTO>> findAll() {
        return ResponseEntity.ok(service.findAll());
    }

    @GetMapping("/{productId}")
    public ResponseEntity<StockResponseDTO> get(@PathVariable Long productId) {
        return ResponseEntity.ok(service.getStock(productId));
    }

    @PostMapping("/{productId}/movements")
    public ResponseEntity<StockResponseDTO> move(@PathVariable Long productId, @Valid @RequestBody StockMovementRequestDTO dto) {
        return ResponseEntity.ok(service.move(productId, dto));
    }

    @GetMapping("/{productId}/movements")
    public ResponseEntity<List<StockMovement>> movements(@PathVariable Long productId) {
        return ResponseEntity.ok(service.movements(productId));
    }
}