# ADR 0015 — Déterministe d'abord, sobriété en tokens dès la conception

**Statut :** Proposée

## Contexte
Tout futur appel à un LLM coûte des tokens, donc du coût et de la latence, et le plafond d'appels (ADR 0005) ne limite que leur nombre. Mouna veut ces techniques en amont, pas en optimisation tardive. Aucun fournisseur n'est favorisé ; les adaptateurs de l'ADR 0014 portent ces techniques.

## Principes (Mouna, 17 déc. 2026)
1. **Le code déterministe est la voie par défaut.** Tout ce que des règles, du calcul ou une table savent faire se fait sans LLM.
2. **Un LLM, et a fortiori un raisonnement approfondi (« thinking »), n'intervient que lorsque c'est pertinent.** Critère proposé : l'appel n'est déclenché que si (a) les règles ne peuvent pas produire le résultat (par exemple texte libre ambigu qu'aucune règle n'interprète) et (b) le gain attendu justifie le coût en tokens, selon des seuils en configuration (ADR 0012). Le raisonnement approfondi est désactivé par défaut et activé par cas d'usage, jamais globalement. Les seuils sont à valider sur le simulateur, pas inventés.
3. **L'optimisation des coûts en tokens est le but technique « backend » du projet.** Son indicateur principal, mesuré par le simulateur : tokens par rush et par commande, et part des décisions prises sans appel à un LLM.

## Décision
Tout adaptateur de fournisseur externe respecte, dès sa première version :
- un **budget de tokens par appel** (entrée et sortie), en configuration (ADR 0012) ;
- un **contexte réduit au nécessaire** : données agrégées du moteur plutôt que le journal brut, consigne courte, sortie structurée courte ;
- un **cache** des réponses pour une entrée identique ;
- le **regroupement** des appels quand plusieurs propositions peuvent être demandées ensemble ;
- le **plus petit modèle suffisant**, choisi par configuration et par critères de succès, jamais par habitude ;
- une **mesure de consommation par adaptateur** (tokens entrée/sortie, appels, coups de cache), exposée dans le rapport du simulateur avec graine et config (SPEC § 8).

## Conséquences
- Le cache sert aussi au rejeu reproductible du simulateur (NFR-5).
- Les budgets sont des hypothèses à valider, documentées comme telles (SPEC § 11).
- L'adaptateur à règles (ADR 0013) consomme zéro token ; la mesure vaut zéro et est rapportée comme telle.

## Critère de vérification
Un test échoue si un adaptateur externe n'a pas de budget configuré, ou si une requête dépasse son budget d'entrée. Le rapport du simulateur affiche, par adaptateur, tokens et coups de cache pour un scénario donné.

## Questions ouvertes
- Valeurs des budgets et taille de cache : à définir (SPEC § 7).
- Méthode de comptage des tokens, propre à chaque fournisseur : à préciser dans chaque adaptateur.
