package com.sahtek.journal;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.sql.Timestamp;
import java.time.Clock;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/** Journal en ajout seul : on ajoute et on relit, jamais de modification ni de suppression. */
@Repository
public class EventJournal {

    private final JdbcTemplate jdbc;
    private final ObjectMapper mapper;
    private final Clock clock;
    private final ApplicationEventPublisher events;

    public EventJournal(JdbcTemplate jdbc, ObjectMapper mapper, Clock clock, ApplicationEventPublisher events) {
        this.jdbc = jdbc;
        this.mapper = mapper;
        this.clock = clock;
        this.events = events;
    }

    public long append(String type, int version, Object payload) {
        String json;
        try {
            json = mapper.writeValueAsString(payload);
        } catch (JacksonException e) {
            throw new IllegalArgumentException("Payload non sérialisable pour l'événement " + type, e);
        }
        long id = jdbc.queryForObject(
                "INSERT INTO events(type, version, occurred_at, payload) VALUES (?, ?, ?, ?::jsonb) RETURNING id",
                Long.class, type, version, Timestamp.from(clock.instant()), json);
        events.publishEvent(new JournalAppended(id, type));
        return id;
    }

    public List<JournalEvent> readAll() {
        return jdbc.query("SELECT id, type, version, occurred_at, payload FROM events ORDER BY id",
                (rs, i) -> new JournalEvent(rs.getLong("id"), rs.getString("type"), rs.getInt("version"),
                        rs.getTimestamp("occurred_at").toInstant(), parse(rs.getString("payload"))));
    }

    /** Événements d'un ou plusieurs types, du plus ancien au plus récent. */
    public List<JournalEvent> readByTypes(List<String> types) {
        String marks = String.join(",", types.stream().map(t -> "?").toList());
        return jdbc.query("SELECT id, type, version, occurred_at, payload FROM events WHERE type IN (" + marks
                        + ") ORDER BY id",
                (rs, i) -> new JournalEvent(rs.getLong("id"), rs.getString("type"), rs.getInt("version"),
                        rs.getTimestamp("occurred_at").toInstant(), parse(rs.getString("payload"))),
                types.toArray());
    }

    /** Empreinte des événements d'un type (nombre et dernier id) : change dès qu'on en ajoute, même après un TRUNCATE. */
    public String stamp(String type) {
        return jdbc.queryForObject("SELECT count(*) || ':' || COALESCE(max(id), 0) FROM events WHERE type = ?",
                String.class, type);
    }

    /** Verrou de transaction : sérialise les écritures qui dépendent du stock (commande, lot). */
    public void lockForWrite() {
        jdbc.queryForObject("SELECT pg_advisory_xact_lock(7001)::text", String.class);
    }

    private JsonNode parse(String json) {
        try {
            return mapper.readTree(json);
        } catch (JacksonException e) {
            throw new IllegalStateException("Payload illisible dans le journal", e);
        }
    }
}
