package com.sahtek.access;

/** Compte du backoffice. Le code haché n'en fait pas partie : il ne sort jamais de {@link AccountService}. */
public record Account(String id, String name, Role role, boolean active) {}
