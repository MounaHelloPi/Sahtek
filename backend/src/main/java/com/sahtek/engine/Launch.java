package com.sahtek.engine;

/** Proposition de lancement d'un lot : niveau d'urgence, temps avant rupture estimé et quantité. */
public record Launch(AlertLevel level, double minutesUntilRupture, int quantity) {}
