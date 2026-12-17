# ADR 0014 — Couche d'abstraction du fournisseur, distincte de `Recommender`

**Statut :** Acceptée

## Contexte
Mouna veut pouvoir changer de fournisseur (LLM hébergé, modèle local ou autre) sans toucher au métier. `Recommender` (ADR 0003) sépare les règles de l'assistant, mais ne dit pas comment l'assistant parle à un fournisseur. Aucun fournisseur n'est favorisé : les critères de succès trancheront (ADR 0013).

## Décision
Le module `recommendation` définit une interface de fournisseur, par exemple `ProviderClient`, distincte de `Recommender`. Elle prend une demande neutre (contexte, consigne, format de sortie attendu) et rend une réponse structurée, ou une erreur typée (indisponible, quota, réponse invalide). `AgentRecommender` ne dépend que de cette interface. Chaque fournisseur est un adaptateur dans son propre package, choisi par configuration. Le coupe-circuit et le plafond (ADR 0005) enveloppent l'interface, pas un fournisseur. Version livrée : adaptateur à règles (ADR 0013).

## Conséquences
- Changer de fournisseur = ajouter ou remplacer un adaptateur et une ligne de configuration.
- Aucun type, nom de modèle ou format propre à un fournisseur ne sort de son adaptateur.
- Un faux adaptateur déterministe sert aux tests et au simulateur (NFR-5).

## Critère de vérification
Un test d'architecture (ArchUnit ou équivalent) échoue si un package hors `recommendation` ou hors d'un adaptateur importe un client de fournisseur. Preuve de réversibilité : le même scénario de simulateur passe avec deux adaptateurs (règles et faux), sans modifier `engine`, `kitchen` ni les écrans.

## Questions ouvertes
- Forme exacte de la demande et de la réponse : à définir avec la première tranche agent.
- Critères de succès (coût, latence, repli, testabilité, confidentialité) et leurs seuils : à fixer avant tout choix de LLM.
- Le jour où un LLM serait envisagé : comparer Spring AI (bibliothèque d'abstraction multi-fournisseurs) avec un adaptateur écrit à la main derrière `ProviderClient`. Comparaison neutre entre fournisseurs, sur les mêmes critères de succès (coût, latence, repli, testabilité, confidentialité, budget de tokens de l'ADR 0015) et sur la capacité à garder l'interface de ce document inchangée. Ni l'un ni l'autre n'est favorisé a priori ; sans LLM branché, rien n'est à décider (ADR 0013).
