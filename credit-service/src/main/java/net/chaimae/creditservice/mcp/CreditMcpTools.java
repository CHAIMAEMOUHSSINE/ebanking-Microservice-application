package net.chaimae.creditservice.mcp;

import net.chaimae.creditservice.dto.CreditDecisionRequest;
import net.chaimae.creditservice.dto.TelegramCreditRequestCreate;
import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.entities.CreditStatus;
import net.chaimae.creditservice.entities.CreditType;
import net.chaimae.creditservice.service.CreditService;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;

/**
 * MCP tools exposed on /mcp so the eBank AI Telegram assistant can read and submit credit requests.
 * submit_credit_request resolves the client from the telegramUserId association stored in the backend
 * (created from the authenticated Angular session), never from a client-provided customerId.
 */
@Component
public class CreditMcpTools {

    private static final BigDecimal MIN_AMOUNT = new BigDecimal("100");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("10000000");

    private final CreditService creditService;

    public CreditMcpTools(CreditService creditService) {
        this.creditService = creditService;
    }

    @McpTool(name = "get_all_credit_requests",
            description = "Lister toutes les demandes de crédit du backend (référence, client, type, montant, durée, objet, statut, canal, dates).")
    public List<CreditRequest> getAllCreditRequests() {
        return creditService.getCredits(null, null);
    }

    @McpTool(name = "get_credit_requests_by_customer",
            description = "Lister les demandes de crédit d'un client à partir de son identifiant customerId.")
    public List<CreditRequest> getCreditRequestsByCustomer(
            @McpToolParam(description = "Identifiant du client", required = true) Long customerId) {
        return creditService.getCreditsByCustomer(customerId);
    }

    @McpTool(name = "get_credit_requests_by_status",
            description = "Lister les demandes de crédit filtrées par statut : PENDING (en attente), APPROVED (acceptée) ou REJECTED (refusée).")
    public List<CreditRequest> getCreditRequestsByStatus(
            @McpToolParam(description = "Statut : PENDING, APPROVED ou REJECTED", required = true) String status) {
        return creditService.getCredits(parseStatus(status), null);
    }

    @McpTool(name = "get_credit_request_by_id",
            description = "Récupérer une demande de crédit par son identifiant id.")
    public CreditRequest getCreditRequestById(
            @McpToolParam(description = "Identifiant de la demande de crédit", required = true) Long id) {
        return creditService.getCreditById(id);
    }

    @McpTool(name = "get_credit_request_by_reference",
            description = "Récupérer une demande de crédit par sa référence, par exemple CR-2026-001.")
    public CreditRequest getCreditRequestByReference(
            @McpToolParam(description = "Référence de la demande, par exemple CR-2026-001", required = true) String reference) {
        return creditService.getCredits(null, null).stream()
                .filter(request -> reference != null && reference.trim().equalsIgnoreCase(request.getReference()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Aucune demande de crédit trouvée avec la référence " + reference));
    }

    @McpTool(name = "submit_credit_request",
            description = "Transmettre au microservice Crédit une demande confirmée par l'utilisateur Telegram. IMPORTANT : affiche d'abord le récapitulatif (montant, durée) et n'appelle cet outil avec confirmed=true qu'après une confirmation explicite de l'utilisateur. Le client est identifié par telegramUserId grâce à l'association créée depuis Angular.")
    public CreditRequest submitCreditRequest(
            @McpToolParam(description = "Identifiant Telegram de l'utilisateur (telegramUserId) fourni dans le contexte de la conversation", required = true) Long telegramUserId,
            @McpToolParam(description = "Montant du crédit en MAD (entre 100 et 10000000)", required = true) Double amount,
            @McpToolParam(description = "Durée du crédit en mois (entre 6 et 360)", required = true) Integer durationMonths,
            @McpToolParam(description = "Type de crédit facultatif : PERSONAL, AUTO, MORTGAGE ou BUSINESS", required = false) String creditType,
            @McpToolParam(description = "Objet facultatif de la demande", required = false) String purpose,
            @McpToolParam(description = "Doit être true uniquement après confirmation explicite de l'utilisateur", required = true) Boolean confirmed) {
        if (!Boolean.TRUE.equals(confirmed)) {
            throw new IllegalArgumentException(
                    "Confirmation explicite requise : affiche d'abord le récapitulatif de la demande et attends que l'utilisateur confirme avant d'appeler submit_credit_request.");
        }
        if (telegramUserId == null) {
            throw new IllegalArgumentException("telegramUserId est obligatoire pour identifier le client.");
        }
        if (amount == null || BigDecimal.valueOf(amount).compareTo(MIN_AMOUNT) < 0
                || BigDecimal.valueOf(amount).compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Le montant doit être compris entre 100 et 10 000 000 MAD.");
        }
        if (durationMonths == null || durationMonths < 6 || durationMonths > 360) {
            throw new IllegalArgumentException("La durée doit être comprise entre 6 et 360 mois.");
        }
        TelegramCreditRequestCreate payload = new TelegramCreditRequestCreate(
                telegramUserId,
                BigDecimal.valueOf(amount),
                durationMonths,
                parseCreditType(creditType),
                trimToNull(purpose));
        return creditService.createCreditForTelegram(telegramUserId, payload);
    }

    @McpTool(name = "approve_credit_request",
            description = "Accepter une demande de crédit en attente (statut PENDING).")
    public CreditRequest approveCreditRequest(
            @McpToolParam(description = "Identifiant de la demande de crédit", required = true) Long id,
            @McpToolParam(description = "Nom du conseiller", required = false) String advisorName,
            @McpToolParam(description = "Commentaire facultatif", required = false) String comment) {
        return creditService.approveCredit(id, new CreditDecisionRequest(advisorName, comment));
    }

    @McpTool(name = "reject_credit_request",
            description = "Refuser une demande de crédit en attente (statut PENDING). Un motif de refus est obligatoire.")
    public CreditRequest rejectCreditRequest(
            @McpToolParam(description = "Identifiant de la demande de crédit", required = true) Long id,
            @McpToolParam(description = "Nom du conseiller", required = false) String advisorName,
            @McpToolParam(description = "Motif du refus (obligatoire)", required = true) String comment) {
        return creditService.rejectCredit(id, new CreditDecisionRequest(advisorName, comment));
    }

    private CreditType parseCreditType(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String normalized = normalize(value);
        return switch (normalized) {
            case "PERSONAL", "PERSONNEL", "CREDIT PERSONNEL", "PRET PERSONNEL" -> CreditType.PERSONAL;
            case "AUTO", "CREDIT AUTO", "VOITURE" -> CreditType.AUTO;
            case "MORTGAGE", "IMMOBILIER", "CREDIT IMMOBILIER" -> CreditType.MORTGAGE;
            case "BUSINESS", "PROFESSIONNEL", "CREDIT PROFESSIONNEL", "PRO" -> CreditType.BUSINESS;
            default -> throw new IllegalArgumentException(
                    "Type de crédit invalide : " + value + ". Valeurs acceptées : PERSONAL, AUTO, MORTGAGE, BUSINESS.");
        };
    }

    private CreditStatus parseStatus(String value) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException("Le statut est obligatoire (PENDING, APPROVED, REJECTED).");
        }
        String normalized = normalize(value);
        return switch (normalized) {
            case "PENDING", "EN ATTENTE", "EN_ATTENTE" -> CreditStatus.PENDING;
            case "APPROVED", "APPROUVE", "APPROUVEE", "ACCEPTE", "ACCEPTEE" -> CreditStatus.APPROVED;
            case "REJECTED", "REJETE", "REJETEE", "REFUSE", "REFUSEE" -> CreditStatus.REJECTED;
            default -> throw new IllegalArgumentException(
                    "Statut invalide : " + value + ". Valeurs acceptées : PENDING, APPROVED, REJECTED.");
        };
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String normalize(String value) {
        String decomposed = Normalizer.normalize(value.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return decomposed.replaceAll("\\p{M}+", "").toUpperCase(Locale.ROOT);
    }
}
