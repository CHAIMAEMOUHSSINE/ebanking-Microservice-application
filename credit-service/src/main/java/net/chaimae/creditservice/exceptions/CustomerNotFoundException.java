package net.chaimae.creditservice.exceptions;

public class CustomerNotFoundException extends RuntimeException {

    public CustomerNotFoundException(Long customerId) {
        super("Client introuvable avec l'id " + customerId);
    }

    public CustomerNotFoundException(String message) {
        super(message);
    }
}
