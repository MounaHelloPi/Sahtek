package com.sahtek.orders;

/** Commande passée après l'heure limite (FR-5). Réponse 409. */
public class OrdersClosedException extends RuntimeException {
    public OrdersClosedException(String cutoff) {
        super("Les commandes sont closes pour aujourd’hui (heure limite : " + cutoff + ")");
    }
}
