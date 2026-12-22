package com.sahtek.access;

/** Demande de gestion de compte refusée : nom ou code invalide, règle de sécurité (HTTP 400). */
public class InvalidAccountException extends RuntimeException {
    public InvalidAccountException(String message) {
        super(message);
    }
}
