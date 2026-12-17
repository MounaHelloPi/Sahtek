package com.sahtek.journal;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Instant;

/** Un événement du journal. {@code version} est la version du schéma du payload (ADR 0002). */
public record JournalEvent(long id, String type, int version, Instant occurredAt, JsonNode payload) {}
