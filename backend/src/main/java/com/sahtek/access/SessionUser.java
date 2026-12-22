package com.sahtek.access;

import java.time.Instant;

/** Compte connecté, gardé dans la session HTTP. {@code loginAt} sert à l'expiration absolue (8 h). */
public record SessionUser(String accountId, String name, Role role, Instant loginAt) {}
