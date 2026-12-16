# ADR 0007 — SSE pour le stock en direct

**Statut :** Acceptée

## Contexte
La vitrine doit refléter en direct les portions épuisées et le bandeau d'activité (FR-1c, FR-1d, FR-3), avec une mise à jour en quelques secondes (NFR-4). Le flux va du serveur vers le navigateur uniquement.

## Décision
Server-Sent Events (SSE) pour pousser les changements de disponibilité et d'activité vers le front React.

## Conséquences
- Plus simple que WebSocket pour un flux à sens unique, passe par HTTP standard.
- Le flux public ne transporte que « disponible / bientôt de retour », jamais de quantité (voir ADR 0010).

## Questions ouvertes
- Reconnexion, reprise après coupure et passage à l'échelle derrière un répartiteur : non traités dans les documents.
