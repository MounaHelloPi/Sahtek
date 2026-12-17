package com.sahtek.orders;

import java.math.BigDecimal;
import java.time.Instant;

/** Réponse au client : jamais de quantité en stock (ADR 0010). */
public record OrderConfirmation(String orderId, BigDecimal total, Instant placedAt) {}
