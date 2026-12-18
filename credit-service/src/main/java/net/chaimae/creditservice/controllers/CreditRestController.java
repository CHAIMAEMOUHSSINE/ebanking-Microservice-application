package net.chaimae.creditservice.controllers;

import jakarta.validation.Valid;
import net.chaimae.creditservice.dto.ClientCreditRequestCreate;
import net.chaimae.creditservice.dto.CreditDecisionRequest;
import net.chaimae.creditservice.dto.CreditRequestUpdate;
import net.chaimae.creditservice.dto.CreditStatisticsResponse;
import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.entities.CreditStatus;
import net.chaimae.creditservice.security.AuthenticatedUser;
import net.chaimae.creditservice.security.CurrentUserService;
import net.chaimae.creditservice.service.CreditService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping({"/api/credits", "/credits"})
public class CreditRestController {

    private final CreditService creditService;
    private final CurrentUserService currentUserService;

    public CreditRestController(CreditService creditService, CurrentUserService currentUserService) {
        this.creditService = creditService;
        this.currentUserService = currentUserService;
    }

    /**
     * Client deposit endpoint. The customer identity always comes from the Keycloak JWT:
     * Angular cannot choose a customerId.
     */
    @PostMapping
    public ResponseEntity<CreditRequest> createCredit(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ClientCreditRequestCreate request) {
        AuthenticatedUser user = currentUserService.resolve(jwt);
        CreditRequest created = creditService.createCreditForClient(user, request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/me")
    public List<CreditRequest> getMyCredits(@AuthenticationPrincipal Jwt jwt) {
        AuthenticatedUser user = currentUserService.resolve(jwt);
        return creditService.getCreditsByCustomer(user.customerId());
    }

    @GetMapping
    public List<CreditRequest> getCredits(
            @RequestParam(required = false) CreditStatus status,
            @RequestParam(required = false) Long customerId) {
        return creditService.getCredits(status, customerId);
    }

    @GetMapping("/statistics")
    public CreditStatisticsResponse getStatistics(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return creditService.getStatistics(from, to);
    }

    @GetMapping("/reference/{reference}")
    public CreditRequest getCreditByReference(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String reference) {
        return creditService.getCreditByReference(reference, currentUserService.resolve(jwt));
    }

    @GetMapping("/{id}")
    public CreditRequest getCreditById(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id) {
        return creditService.getCreditById(id, currentUserService.resolve(jwt));
    }

    @GetMapping("/customer/{customerId}")
    public List<CreditRequest> getCreditsByCustomer(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long customerId) {
        return creditService.getCreditsByCustomer(customerId, currentUserService.resolve(jwt));
    }

    @PutMapping("/{id}")
    public CreditRequest updateCredit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody CreditRequestUpdate request) {
        return creditService.updateCredit(id, request, currentUserService.resolve(jwt));
    }

    @PatchMapping("/{id}/approve")
    public CreditRequest approveCredit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CreditDecisionRequest decision) {
        return creditService.approveCredit(id, withAdvisorName(decision, jwt));
    }

    @PatchMapping("/{id}/reject")
    public CreditRequest rejectCredit(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long id,
            @Valid @RequestBody(required = false) CreditDecisionRequest decision) {
        return creditService.rejectCredit(id, withAdvisorName(decision, jwt));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCredit(@PathVariable Long id) {
        creditService.deleteCredit(id);
        return ResponseEntity.noContent().build();
    }

    private CreditDecisionRequest withAdvisorName(CreditDecisionRequest decision, Jwt jwt) {
        String advisorName = decision != null ? decision.advisorName() : null;
        String comment = decision != null ? decision.comment() : null;
        if ((advisorName == null || advisorName.isBlank()) && jwt != null) {
            String claimName = jwt.getClaimAsString("name");
            if (claimName == null || claimName.isBlank()) {
                claimName = jwt.getClaimAsString("preferred_username");
            }
            if (claimName != null && !claimName.isBlank()) {
                advisorName = claimName;
            }
        }
        return new CreditDecisionRequest(advisorName, comment);
    }
}
