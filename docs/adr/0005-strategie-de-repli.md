# ADR 0005 — Stratégie de repli : coupe-circuit, plafond, mode manuel

**Statut :** Acceptée

## Contexte
La clé API peut être épuisée ou le service LLM en panne ; le restaurant doit continuer à fonctionner (FR-19, NFR-1).

## Décision
`AgentRecommender` est enveloppé d'un coupe-circuit (Resilience4j) et d'un plafond quotidien d'appels. En cas d'échec ou de quota atteint, bascule vers `RulesRecommender` et mode manuel (formulaires, FR-20), avec bandeau visible « Mode manuel ». Côté client, le chat disparaît avec un message clair et la vitrine fonctionne seule.

## Conséquences
- Mêmes écrans avec ou sans agent ; l'ergonomie du mode manuel est un critère de design (SPEC § 6b).
- Le plafond d'appels est une configuration, et le coût d'appels par rush est une métrique (SPEC § 8).

## Questions ouvertes
- Valeur du plafond quotidien, seuils et durée d'ouverture du coupe-circuit : à définir (SPEC § 7).
