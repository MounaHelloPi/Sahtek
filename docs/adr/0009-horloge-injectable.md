# ADR 0009 — Horloge injectable

**Statut :** Acceptée

## Contexte
Les alertes (FR-8), la fraîcheur des bacs (FR-10) et l'escalade (FR-14) dépendent du temps. Le simulateur accélère l'horloge (FR-21) et doit être reproductible (NFR-5).

## Décision
Jamais d'`Instant.now()` ni de `LocalDateTime.now()` direct : toujours un `java.time.Clock` injecté.

## Conséquences
- Tests unitaires et simulateur déterministes (même graine + même config = mêmes résultats).
- Règle à faire respecter en revue ou par un contrôle automatique.

## Questions ouvertes
- Fuseau horaire de référence du restaurant : non précisé.
