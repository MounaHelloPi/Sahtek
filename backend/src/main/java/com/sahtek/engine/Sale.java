package com.sahtek.engine;

import java.time.Instant;

/** Une vente observée : sert à estimer le rythme (FR-7). */
public record Sale(Instant at, int quantity) {}
