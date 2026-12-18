package net.chaimae.creditservice.service;

import net.chaimae.creditservice.client.CustomerClient;
import net.chaimae.creditservice.dto.CustomerDto;
import net.chaimae.creditservice.dto.TelegramAssociationCodeResponse;
import net.chaimae.creditservice.dto.TelegramLinkStatusResponse;
import net.chaimae.creditservice.entities.TelegramAssociationCode;
import net.chaimae.creditservice.entities.TelegramLink;
import net.chaimae.creditservice.exceptions.BusinessRuleException;
import net.chaimae.creditservice.exceptions.ResourceNotFoundException;
import net.chaimae.creditservice.repository.TelegramAssociationCodeRepository;
import net.chaimae.creditservice.repository.TelegramLinkRepository;
import net.chaimae.creditservice.security.AuthenticatedUser;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

/**
 * Secure Telegram <-> E-Bank client association:
 * 1. an authenticated client asks Angular/backend for a short-lived single-use code;
 * 2. the client sends that code to the Telegram bot (/link CODE or deep link /start CODE);
 * 3. the bot calls the internal associate endpoint and the backend stores the mapping
 *    between the E-Bank identity (customer + Keycloak subject) and the telegramUserId.
 */
@Service
public class TelegramAssociationService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 8;

    private final SecureRandom secureRandom = new SecureRandom();
    private final TelegramAssociationCodeRepository codeRepository;
    private final TelegramLinkRepository linkRepository;
    private final CustomerClient customerClient;
    private final String botUsername;
    private final long ttlMinutes;

    public TelegramAssociationService(
            TelegramAssociationCodeRepository codeRepository,
            TelegramLinkRepository linkRepository,
            CustomerClient customerClient,
            @Value("${ebank.telegram.bot-username:Ebank004bot}") String botUsername,
            @Value("${ebank.telegram.association-code-ttl-minutes:10}") long ttlMinutes) {
        this.codeRepository = codeRepository;
        this.linkRepository = linkRepository;
        this.customerClient = customerClient;
        this.botUsername = botUsername;
        this.ttlMinutes = ttlMinutes;
    }

    @Transactional
    public TelegramAssociationCodeResponse generateCode(AuthenticatedUser user) {
        if (user == null || user.customerId() == null) {
            throw new AccessDeniedException("Aucun client E-Bank associé à ce compte.");
        }
        LocalDateTime now = LocalDateTime.now();

        // Only one active code per customer: invalidate the previous unused codes.
        List<TelegramAssociationCode> previousCodes = codeRepository.findByCustomerIdAndUsedAtIsNull(user.customerId());
        for (TelegramAssociationCode previous : previousCodes) {
            previous.setUsedAt(now);
        }
        codeRepository.saveAll(previousCodes);

        String code = generateUniqueCode();
        String customerName = resolveCustomerName(user);

        TelegramAssociationCode entity = TelegramAssociationCode.builder()
                .code(code)
                .customerId(user.customerId())
                .customerName(customerName)
                .email(user.email())
                .keycloakSubject(user.subject())
                .createdAt(now)
                .expiresAt(now.plusMinutes(ttlMinutes))
                .build();
        codeRepository.save(entity);

        String deepLink = "https://t.me/" + botUsername + "?start=" + code;
        return new TelegramAssociationCodeResponse(code, entity.getExpiresAt(), botUsername, deepLink);
    }

    @Transactional
    public CustomerDto associate(String rawCode, Long telegramUserId) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST, "Le code d'association est obligatoire.");
        }
        String code = rawCode.trim().toUpperCase(Locale.ROOT);
        TelegramAssociationCode association = codeRepository.findByCode(code)
                .orElseThrow(() -> new BusinessRuleException(HttpStatus.BAD_REQUEST,
                        "Code d'association invalide ou expiré. Générez un nouveau code dans Angular."));

        LocalDateTime now = LocalDateTime.now();
        if (association.getUsedAt() != null) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST,
                    "Ce code d'association a déjà été utilisé. Générez un nouveau code dans Angular.");
        }
        if (association.getExpiresAt().isBefore(now)) {
            throw new BusinessRuleException(HttpStatus.BAD_REQUEST,
                    "Ce code d'association a expiré. Générez un nouveau code dans Angular.");
        }

        // One-to-one mapping: remove any previous association for this Telegram user or this customer.
        linkRepository.findByTelegramUserId(telegramUserId).ifPresent(linkRepository::delete);
        linkRepository.findByCustomerId(association.getCustomerId()).ifPresent(linkRepository::delete);
        linkRepository.flush();

        TelegramLink link = TelegramLink.builder()
                .customerId(association.getCustomerId())
                .customerName(association.getCustomerName())
                .email(association.getEmail())
                .keycloakSubject(association.getKeycloakSubject())
                .telegramUserId(telegramUserId)
                .linkedAt(now)
                .build();
        linkRepository.save(link);

        association.setUsedAt(now);
        association.setUsedByTelegramUserId(telegramUserId);
        codeRepository.save(association);

        return new CustomerDto(link.getCustomerId(), link.getCustomerName(), link.getEmail());
    }

    @Transactional
    public void unlinkByTelegramUserId(Long telegramUserId) {
        linkRepository.deleteByTelegramUserId(telegramUserId);
    }

    @Transactional
    public void unlinkByCustomer(AuthenticatedUser user) {
        if (user == null || user.customerId() == null) {
            throw new AccessDeniedException("Aucun client E-Bank associé à ce compte.");
        }
        linkRepository.deleteByCustomerId(user.customerId());
    }

    public TelegramLinkStatusResponse getStatus(AuthenticatedUser user) {
        if (user == null || user.customerId() == null) {
            throw new AccessDeniedException("Aucun client E-Bank associé à ce compte.");
        }
        return linkRepository.findByCustomerId(user.customerId())
                .map(link -> new TelegramLinkStatusResponse(true, link.getCustomerId(), link.getCustomerName(),
                        link.getEmail(), link.getTelegramUserId(), link.getLinkedAt()))
                .orElseGet(() -> new TelegramLinkStatusResponse(false, user.customerId(), null, user.email(), null, null));
    }

    public CustomerDto getLinkedCustomer(Long telegramUserId) {
        TelegramLink link = linkRepository.findByTelegramUserId(telegramUserId)
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Aucun client E-Bank n'est associé à ce compte Telegram. Générez un code dans Angular puis envoyez /link CODE."));
        return new CustomerDto(link.getCustomerId(), link.getCustomerName(), link.getEmail());
    }

    private String resolveCustomerName(AuthenticatedUser user) {
        try {
            CustomerDto customer = customerClient.getCustomer(user.customerId());
            if (customer.name() != null && !customer.name().isBlank()) {
                return customer.name();
            }
        } catch (RuntimeException ignored) {
            // Fall back to the Keycloak username if Customer-Service is temporarily unavailable.
        }
        return (user.username() != null && !user.username().isBlank())
                ? user.username()
                : "Client #" + user.customerId();
    }

    private String generateUniqueCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder builder = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                builder.append(CODE_ALPHABET.charAt(secureRandom.nextInt(CODE_ALPHABET.length())));
            }
            String code = builder.toString();
            if (codeRepository.findByCode(code).isEmpty()) {
                return code;
            }
        }
        throw new IllegalStateException("Impossible de générer un code d'association unique.");
    }
}
