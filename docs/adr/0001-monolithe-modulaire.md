# ADR 0001 — Monolithe modulaire plutôt que microservices

**Statut :** Acceptée

## Contexte
Projet portfolio, une personne, échéance le 15 janvier 2027. Il faut une architecture propre et démontrable sans le coût d'exploitation de services distribués.

## Décision
Un seul déploiement Spring Boot, découpé en modules : `orders`, `catalog-stock`, `engine`, `kitchen`, `recommendation`, `simulator`. Un module = un package racine ; aucun accès direct aux tables d'un autre module. `engine` ne dépend d'aucun autre module métier (calcul pur). Aucun module hors `recommendation` n'importe le client LLM.

## Conséquences
- Un seul déploiement, un seul PostgreSQL : simple à lancer (Docker Compose) et à tester.
- Les frontières sont tenues par convention et par des tests d'architecture, pas par le réseau : à vérifier en CI.
- Extraire un module en service reste possible plus tard, mais n'est pas un objectif.

## Questions ouvertes
- Outil de contrôle des dépendances entre modules (non précisé dans les documents).
