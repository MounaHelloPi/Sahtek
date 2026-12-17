-- Journal d'événements en ajout seul (ADR 0002). Stock et métriques se reconstruisent depuis cette table.
CREATE TABLE events (
    id          BIGSERIAL PRIMARY KEY,
    type        TEXT        NOT NULL,
    version     INT         NOT NULL,
    occurred_at TIMESTAMPTZ NOT NULL,
    payload     JSONB       NOT NULL
);

CREATE FUNCTION events_append_only() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'Le journal d''événements est en ajout seul (ADR 0002)';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER events_no_update_delete
    BEFORE UPDATE OR DELETE ON events
    FOR EACH ROW EXECUTE FUNCTION events_append_only();
