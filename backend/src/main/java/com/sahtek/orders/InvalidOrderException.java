package com.sahtek.orders;

/** Commande mal formée (aucune portion, adresse manquante en livraison…). Réponse 400. */
public class InvalidOrderException extends RuntimeException {
    public InvalidOrderException(String message) {
        super(message);
    }
}
