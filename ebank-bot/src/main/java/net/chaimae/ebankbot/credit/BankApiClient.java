package net.chaimae.ebankbot.credit;

import java.util.List;

public interface BankApiClient {

    /**
     * Associates a telegramUserId with an E-Bank client using a temporary code generated
     * from the authenticated Angular session. The backend validates and consumes the code.
     */
    CustomerInfo associateTelegram(String code, Long telegramUserId);

    void unlinkTelegram(Long telegramUserId);

    CustomerInfo getTelegramLink(Long telegramUserId);

    CreditRequestInfo submitTelegramCredit(TelegramCreditPayload payload);

    List<CreditRequestInfo> getTelegramCredits(Long telegramUserId);
}
