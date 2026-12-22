package com.sahtek.learning;

/** Vote refusé : mot qui ne passe pas la validation de forme, portion inconnue, ou plafond de débit atteint. */
public class InvalidVoteException extends RuntimeException {

    private final boolean rateLimited;

    public InvalidVoteException(String message, boolean rateLimited) {
        super(message);
        this.rateLimited = rateLimited;
    }

    public boolean rateLimited() {
        return rateLimited;
    }
}
