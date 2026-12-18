package net.chaimae.creditservice.controllers;

import jakarta.validation.Valid;
import net.chaimae.creditservice.dto.CustomerDto;
import net.chaimae.creditservice.dto.TelegramAssociationRequest;
import net.chaimae.creditservice.dto.TelegramUnlinkRequest;
import net.chaimae.creditservice.service.TelegramAssociationService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Internal endpoints called by the Telegram bot (protected by BotApiKeyFilter).
 */
@RestController
@RequestMapping("/api/internal/telegram")
public class TelegramInternalController {

    private final TelegramAssociationService associationService;

    public TelegramInternalController(TelegramAssociationService associationService) {
        this.associationService = associationService;
    }

    @PostMapping("/associate")
    public CustomerDto associate(@Valid @RequestBody TelegramAssociationRequest request) {
        return associationService.associate(request.code(), request.telegramUserId());
    }

    @PostMapping("/unlink")
    public ResponseEntity<Void> unlink(@Valid @RequestBody TelegramUnlinkRequest request) {
        associationService.unlinkByTelegramUserId(request.telegramUserId());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/link/{telegramUserId}")
    public CustomerDto getLink(@PathVariable Long telegramUserId) {
        return associationService.getLinkedCustomer(telegramUserId);
    }
}
