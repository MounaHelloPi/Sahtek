package com.sahtek.journal;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Journal en ajout seul : on ajoute et on relit, jamais de modification ni de suppression. */
@Repository
public class EventJournal {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Clock clock;

    public EventJournal(JdbcTemplate jdbc, ObjectMapper mapper, Clock clock) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.clock = clock;
    }

    public long append(String type, int version, Object payload) {
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (JsonProcessingException e) {
            throw new IllegalArgumentException("Payload non sérialisable pour l'événement " + type, e);
        }
        return jdbc.queryForObject(
                "INSERT INTO events(type, version, occurred_at, payload) VALUES (?, ?, ?, ?::jsonb) RETURNING id",
                Long.class, type, version, Timestamp.from(clock.instant()), json);
    }

    public List<JournalEvent> readAll() {
        return jdbc.query("SELECT id, type, version, occurred_at, payload FROM events ORDER BY id",
                (rs, i) -> new JournalEvent(rs.getLong("id"), rs.getString("type"), rs.getInt("version"),
                        rs.getTimestamp("occurred_at").toInstant(), parse(rs.getString("payload"))));
    }

    /** Verrou de transaction : sérialise les écritures qui dépendent du stock (commande, lot). */
    public void lockForWrite() {
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(7001)::text", String.class);
    }

    private JsonNode parse(String json) {
        try {
            return mapper.readTree(json);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Payload illisible dans le journal", e);
        }
    }
}
