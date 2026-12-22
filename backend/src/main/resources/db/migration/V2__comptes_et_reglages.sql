-- Comptes du backoffice (cuisine, opérateur, administrateur). Le code personnel n'est jamais stocké en clair (BCrypt).
-- Les changements de compte et de réglage sont aussi écrits dans le journal en ajout seul (ADR 0002, ADR 0021).
CREATE TABLE accounts (
    id         TEXT PRIMARY KEY,
    name       TEXT        NOT NULL,
    role       TEXT        NOT NULL CHECK (role IN ('cuisine', 'operateur', 'admin')),
    pin_hash   TEXT        NOT NULL,
    active     BOOLEAN     NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL
);

-- Relire les réglages et le journal des changements sans parcourir tous les événements.
CREATE INDEX events_type_idx ON events (type, id);
