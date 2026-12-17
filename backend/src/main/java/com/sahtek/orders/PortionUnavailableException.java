package com.sahtek.orders;

public class PortionUnavailableException extends RuntimeException {
    private final String portionId;

    public PortionUnavailableException(String portionId) {
        super("Bientôt de retour");
        this.portionId = portionId;
    }

    public String portionId() {
        return portionId;
    }
}
