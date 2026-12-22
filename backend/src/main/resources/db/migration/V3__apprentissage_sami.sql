-- Auto-apprentissage de Sami (ADR 0019). Trois tables du module « learning », jamais lues par un autre module.
-- La source de vérité est le journal en ajout seul (events) ; ces tables en sont des projections.
-- Données SIMULÉES. Aucune phrase entière n'est stockée : des mots isolés ayant passé la validation de forme.

-- Candidates du lexique : les « proposals » de Sami (ADR 0004). Seule la promotion écrit le lexique actif.
CREATE TABLE sami_lexicon_candidates (
    word       TEXT        NOT NULL,
    portion_id TEXT        NOT NULL,
    status     TEXT        NOT NULL CHECK (status IN ('CANDIDATE', 'READY_FOR_REVIEW', 'REJECTED', 'PROMOTED')),
    first_seen TIMESTAMPTZ NOT NULL,
    last_seen  TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (word, portion_id)
);

-- Un vote par client et par couple (mot, portion). Le client est un identifiant de session haché (SHA-256).
CREATE TABLE sami_votes (
    voter      TEXT        NOT NULL,
    word       TEXT        NOT NULL,
    portion_id TEXT        NOT NULL,
    positive   BOOLEAN     NOT NULL,
    voted_at   TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (voter, word, portion_id)
);
CREATE INDEX sami_votes_time_idx ON sami_votes (voted_at);

-- Lexique appris actif : projection du journal (LEXICON_ENTRY_PROMOTED / REVOKED). version = id de l'événement.
CREATE TABLE sami_lexicon_entries (
    word        TEXT        NOT NULL,
    portion_id  TEXT        NOT NULL,
    status      TEXT        NOT NULL CHECK (status IN ('ACTIVE', 'REVOKED')),
    version     BIGINT      NOT NULL,
    reviewer    TEXT        NOT NULL,
    reviewed_at TIMESTAMPTZ NOT NULL,
    PRIMARY KEY (word, portion_id)
);
