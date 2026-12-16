# ADR 0013 — Agent à règles avancées, sans LLM dans la version livrée

**Statut :** Proposée

## Contexte
`AgentRecommender` (ADR 0003) devait s'appuyer sur un LLM. Trois pistes ont été comparées, sans préférence de fournisseur : API d'un fournisseur de LLM avec appel d'outils, modèle hébergé en local, agent à règles avancées. Mouna a choisi les règles avancées (16 déc. 2026). Cela contredisait SPEC § 1, FR-17 et FR-35, mis à jour avec cet ADR.

## Décision
Dans la version livrée, l'agent est implémenté par des règles avancées, sans appel à un LLM. Il écrit toujours uniquement dans `proposals`, le moteur valide (ADR 0004), et l'interface `Recommender` reste inchangée (ADR 0003). L'assistant de commande (Sami, FR-35, FR-40) interprète le texte par règles. Un LLM pourra être branché plus tard derrière la même interface.

## Conséquences
- Aucun appel externe, aucune clé API, aucun coût d'appel : résultats reproductibles (NFR-5) et simulateur sans enregistrement de réponses.
- Le coupe-circuit et le plafond d'appels (ADR 0005) n'ont pas d'objet tant qu'aucun LLM n'est branché ; on les garde dans l'architecture et on ne les implémente qu'avec un LLM.
- La règle 1 de `CLAUDE.md` reste vraie, trivialement. La métrique « coût d'appels agent » (SPEC § 8) vaut zéro et sera rapportée comme telle.
- Le volet IA du portfolio est plus faible ; le rapport le dit honnêtement (SPEC § 11).

## Questions ouvertes
- Critères de succès à fixer avant tout futur choix de LLM (coût, latence, repli, testabilité, confidentialité des données) ; ils trancheront le fournisseur, aucun n'est favorisé a priori.
- Distinction concrète entre `RulesRecommender` et l'agent à règles avancées (quelles règles en plus) : à définir.
- Les ADR 0003 et 0005 et le README (coupe-circuit, clé API) sont à relire si un LLM est finalement ajouté.
