package com.bassim.assistantvendeuria.web;

import com.bassim.assistantvendeuria.dto.AssistantSettingsDTO;
import com.bassim.assistantvendeuria.services.AssistantSettingsService;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/settings/assistant")
public class AssistantSettingsController {

    private final AssistantSettingsService settingsService;

    public AssistantSettingsController(AssistantSettingsService settingsService) {
        this.settingsService = settingsService;
    }

    @GetMapping
    public ResponseEntity<AssistantSettingsDTO> get() {
        return ResponseEntity.ok(settingsService.get());
    }

    @PutMapping
    public ResponseEntity<AssistantSettingsDTO> update(@Valid @RequestBody AssistantSettingsDTO dto) {
        return ResponseEntity.ok(settingsService.update(dto));
    }
}
