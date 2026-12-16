# ADR 0002 — Journal d'événements en ajout seul

**Statut :** Acceptée

## Contexte
Le moteur et le simulateur doivent produire des chiffres reproductibles (NFR-5) et le stock doit rester explicable : commande, lot lancé, portion retirée.

## Décision
Les événements (commande, lot lancé, portion retirée) sont ajoutés à un journal en ajout seul, jamais modifiés ni supprimés. Le stock et les métriques se reconstruisent depuis ce journal.

## Conséquences
- Audit et rejeu possibles : le simulateur et les tests peuvent rejouer une journée.
- Les corrections (FR-15 « retiré / jeté ») sont de nouveaux événements, pas des mises à jour.
- Coût : il faut un modèle de projection pour lire le stock rapidement.

## Questions ouvertes
- Stockage du journal (table PostgreSQL ou autre) et stratégie de projection/instantanés : non tranchés dans les documents.
- Schéma et versionnement des événements : non définis.
