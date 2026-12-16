# ADR 0003 — Interface `Recommender` à deux implémentations

**Statut :** Acceptée

## Contexte
L'agent IA est optionnel (NFR-1 : tout fonctionne sans LLM) mais les écrans ne doivent pas changer selon qu'il est présent ou non (FR-16).

## Décision
Le module `recommendation` expose l'interface `Recommender`. `RulesRecommender` est l'implémentation par défaut ; `AgentRecommender` est la seconde. Le reste du système ne dépend que de l'interface.

## Conséquences
- Le simulateur peut comparer les trois modes : baseline, moteur seul, moteur + agent (FR-22).
- Le client LLM n'est importé que dans `recommendation`.
- Les deux implémentations doivent renvoyer des propositions de même forme.

## Questions ouvertes
- Mécanisme de sélection de l'implémentation (configuration, profil Spring) : non précisé.
