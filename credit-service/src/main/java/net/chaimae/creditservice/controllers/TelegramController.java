package net.chaimae.creditservice.controllers;

import net.chaimae.creditservice.dto.TelegramAssociationCodeResponse;
import net.chaimae.creditservice.dto.TelegramLinkStatusResponse;
import net.chaimae.creditservice.security.CurrentUserService;
import net.chaimae.creditservice.service.TelegramAssociationService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/telegram")
public class TelegramController {

    private final TelegramAssociationService associationService;
    private final CurrentUserService currentUserService;

    public TelegramController(TelegramAssociationService associationService, CurrentUserService currentUserService) {
        this.associationService = associationService;
        this.currentUserService = currentUserService;
    }

    @PostMapping("/association-code")
    public ResponseEntity<TelegramAssociationCodeResponse> generateAssociationCode(
            @AuthenticationPrincipal Jwt jwt) {
        TelegramAssociationCodeResponse response = associationService.generateCode(currentUserService.resolve(jwt));
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    @GetMapping("/status")
    public TelegramLinkStatusResponse getStatus(@AuthenticationPrincipal Jwt jwt) {
        return associationService.getStatus(currentUserService.resolve(jwt));
    }

    @DeleteMapping("/association")
    public ResponseEntity<Void> unlink(@AuthenticationPrincipal Jwt jwt) {
        associationService.unlinkByCustomer(currentUserService.resolve(jwt));
        return ResponseEntity.noContent().build();
    }
}
