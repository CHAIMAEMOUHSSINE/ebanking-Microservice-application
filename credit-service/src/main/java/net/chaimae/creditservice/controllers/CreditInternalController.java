package net.chaimae.creditservice.controllers;

import jakarta.validation.Valid;
import net.chaimae.creditservice.dto.CustomerDto;
import net.chaimae.creditservice.dto.TelegramCreditRequestCreate;
import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.service.CreditService;
import net.chaimae.creditservice.service.TelegramAssociationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Internal endpoints called by the Telegram bot (protected by BotApiKeyFilter).
 * The client is always resolved from the telegramUserId association.
 */
@RestController
@RequestMapping("/api/internal/credits/telegram")
public class CreditInternalController {

    private final CreditService creditService;
    private final TelegramAssociationService associationService;

    public CreditInternalController(CreditService creditService, TelegramAssociationService associationService) {
        this.creditService = creditService;
        this.associationService = associationService;
    }

    @PostMapping
    public ResponseEntity<CreditRequest> submitTelegramCredit(@Valid @RequestBody TelegramCreditRequestCreate request) {
        CreditRequest created = creditService.createCreditForTelegram(request.telegramUserId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/{telegramUserId}")
    public List<CreditRequest> getTelegramCredits(@PathVariable Long telegramUserId) {
        CustomerDto customer = associationService.getLinkedCustomer(telegramUserId);
        return creditService.getCreditsByCustomer(customer.id());
    }
}
