# ADR 0008 — Pas de Kafka au départ

**Statut :** Acceptée

## Contexte
Le monolithe modulaire (ADR 0001) n'a pas de besoin de diffusion inter-services, et un broker ajoute de l'exploitation (Docker Compose, AWS) sans valeur de démonstration immédiate.

## Décision
Pas de Kafka au départ. Les événements passent derrière une interface, pour qu'un broker puisse être ajouté plus tard sans toucher aux modules.

## Conséquences
- Moins d'infrastructure à déployer et à tester.
- Le journal (ADR 0002) reste la source de vérité.
- Une migration vers un broker demandera d'écrire un adaptateur, pas de refondre les modules.

## Questions ouvertes
- Critère déclenchant l'ajout d'un broker : non défini.
