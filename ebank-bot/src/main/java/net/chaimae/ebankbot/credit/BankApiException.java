package net.chaimae.ebankbot.credit;

public class BankApiException extends RuntimeException {
    public BankApiException(String message) {
        super(message);
    }
}
