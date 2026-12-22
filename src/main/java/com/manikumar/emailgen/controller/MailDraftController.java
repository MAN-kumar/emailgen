package com.manikumar.emailgen.controller;

import java.util.Map;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.manikumar.emailgen.dto.MailDraftRequest;
import com.manikumar.emailgen.dto.MailDraftResponse;
import com.manikumar.emailgen.service.MailComposerService;

@RestController
@RequestMapping("/api/emails")
public class MailDraftController {

    private final MailComposerService composerService;

    public MailDraftController(MailComposerService composerService) {
        this.composerService = composerService;
    }

    @PostMapping("/generate")
    public ResponseEntity<?> generateDraft(@RequestBody(required = false) MailDraftRequest draftInput) {
        if (draftInput == null) {
            return ResponseEntity.badRequest().body(Map.of("error", "Request body is required"));
        }
        if (draftInput.getPurpose() == null || draftInput.getPurpose().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "purpose is required"));
        }
        if (draftInput.getRecipientName() == null || draftInput.getRecipientName().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "recipient_name is required"));
        }
        if (draftInput.getTone() == null || draftInput.getTone().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "tone is required"));
        }

        MailDraftResponse builtDraft = composerService.craftTemplate(draftInput);
        return ResponseEntity.ok(builtDraft);
    }
}