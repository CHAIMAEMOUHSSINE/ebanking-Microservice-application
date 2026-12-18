package net.chaimae.creditservice.mcp;

import net.chaimae.creditservice.dto.CreditDecisionRequest;
import net.chaimae.creditservice.dto.TelegramCreditRequestCreate;
import net.chaimae.creditservice.entities.CreditRequest;
import net.chaimae.creditservice.entities.CreditSource;
import net.chaimae.creditservice.entities.CreditStatus;
import net.chaimae.creditservice.entities.CreditType;
import net.chaimae.creditservice.exceptions.BusinessRuleException;
import net.chaimae.creditservice.service.CreditService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditMcpToolsTest {

    @Mock
    private CreditService creditService;

    @InjectMocks
    private CreditMcpTools tools;

    @Test
    void getAllCreditRequestsDelegatesToService() {
        CreditRequest request = CreditRequest.builder().id(1L).status(CreditStatus.PENDING).build();
        when(creditService.getCredits(null, null)).thenReturn(List.of(request));

        List<CreditRequest> result = tools.getAllCreditRequests();

        assertThat(result).containsExactly(request);
    }

    @Test
    void submitCreditRequestRequiresExplicitConfirmation() {
        assertThatThrownBy(() -> tools.submitCreditRequest(
                555L, 20000.0, 12, null, null, false))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Confirmation explicite requise");
        assertThatThrownBy(() -> tools.submitCreditRequest(
                555L, 20000.0, 12, null, null, null))
                .isInstanceOf(IllegalArgumentException.class);

        verifyNoInteractions(creditService);
    }

    @Test
    void submitCreditRequestValidatesAmountDurationAndTelegramUser() {
        assertThatThrownBy(() -> tools.submitCreditRequest(null, 20000.0, 12, null, null, true))
                .hasMessageContaining("telegramUserId");
        assertThatThrownBy(() -> tools.submitCreditRequest(555L, 50.0, 12, null, null, true))
                .hasMessageContaining("100");
        assertThatThrownBy(() -> tools.submitCreditRequest(555L, 20000.0, 3, null, null, true))
                .hasMessageContaining("6 et 360");
        verifyNoInteractions(creditService);
    }

    @Test
    void submitCreditRequestDelegatesWithTelegramUserIdAndOptionalFields() {
        CreditRequest created = CreditRequest.builder().id(50L).reference("CR-2026-050").status(CreditStatus.PENDING).build();
        when(creditService.createCreditForTelegram(eq(555L), any(TelegramCreditRequestCreate.class))).thenReturn(created);

        CreditRequest result = tools.submitCreditRequest(
                555L, 50000.0, 36, "personnel", "  Achat ordinateur  ", true);

        ArgumentCaptor<TelegramCreditRequestCreate> captor = ArgumentCaptor.forClass(TelegramCreditRequestCreate.class);
        verify(creditService).createCreditForTelegram(eq(555L), captor.capture());
        TelegramCreditRequestCreate sent = captor.getValue();
        assertThat(sent.telegramUserId()).isEqualTo(555L);
        assertThat(sent.amount()).isEqualByComparingTo("50000.0");
        assertThat(sent.durationMonths()).isEqualTo(36);
        assertThat(sent.creditType()).isEqualTo(CreditType.PERSONAL);
        assertThat(sent.purpose()).isEqualTo("Achat ordinateur");
        assertThat(result.getReference()).isEqualTo("CR-2026-050");
    }

    @Test
    void submitCreditRequestAllowsMissingOptionalTypeAndPurpose() {
        when(creditService.createCreditForTelegram(eq(555L), any(TelegramCreditRequestCreate.class)))
                .thenReturn(CreditRequest.builder().id(1L).build());

        tools.submitCreditRequest(555L, 12000.0, 12, null, "   ", true);

        ArgumentCaptor<TelegramCreditRequestCreate> captor = ArgumentCaptor.forClass(TelegramCreditRequestCreate.class);
        verify(creditService).createCreditForTelegram(eq(555L), captor.capture());
        assertThat(captor.getValue().creditType()).isNull();
        assertThat(captor.getValue().purpose()).isNull();
    }

    @Test
    void submitCreditRequestPropagatesUnlinkedTelegramError() {
        when(creditService.createCreditForTelegram(eq(999L), any(TelegramCreditRequestCreate.class)))
                .thenThrow(new BusinessRuleException(HttpStatus.BAD_REQUEST, "Ce compte Telegram n'est pas associé"));

        assertThatThrownBy(() -> tools.submitCreditRequest(999L, 20000.0, 12, null, null, true))
                .isInstanceOf(BusinessRuleException.class)
                .hasMessageContaining("pas associé");
    }

    @Test
    void submitCreditRequestRejectsUnknownType() {
        assertThatThrownBy(() -> tools.submitCreditRequest(
                555L, 1000.0, 12, "CRYPTO", null, true))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Type de crédit invalide");
        verifyNoInteractions(creditService);
    }

    @Test
    void statusFiltersAcceptFrenchLabels() {
        when(creditService.getCredits(any(), eq(null))).thenReturn(List.of());

        tools.getCreditRequestsByStatus("en attente");
        tools.getCreditRequestsByStatus("acceptée");
        tools.getCreditRequestsByStatus("REFUSÉE");

        verify(creditService).getCredits(CreditStatus.PENDING, null);
        verify(creditService).getCredits(CreditStatus.APPROVED, null);
        verify(creditService).getCredits(CreditStatus.REJECTED, null);
    }

    @Test
    void getCreditRequestByReferenceFindsRequest() {
        CreditRequest request = CreditRequest.builder().id(7L).reference("CR-2026-007").status(CreditStatus.PENDING).build();
        when(creditService.getCredits(null, null)).thenReturn(List.of(request));

        assertThat(tools.getCreditRequestByReference("cr-2026-007").getId()).isEqualTo(7L);
        assertThatThrownBy(() -> tools.getCreditRequestByReference("CR-2026-999"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void approveAndRejectDelegateToService() {
        CreditRequest approved = CreditRequest.builder().id(7L).status(CreditStatus.APPROVED).build();
        when(creditService.approveCredit(eq(7L), any(CreditDecisionRequest.class))).thenReturn(approved);
        when(creditService.rejectCredit(eq(8L), any(CreditDecisionRequest.class))).thenReturn(approved);

        tools.approveCreditRequest(7L, "Nadia", "OK");
        tools.rejectCreditRequest(8L, "Nadia", "Revenus insuffisants");

        verify(creditService).approveCredit(7L, new CreditDecisionRequest("Nadia", "OK"));
        verify(creditService).rejectCredit(8L, new CreditDecisionRequest("Nadia", "Revenus insuffisants"));
    }
}
