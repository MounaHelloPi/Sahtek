# Rapport du simulateur de Sami (auto-apprentissage)

> Données simulées. Des clients fictifs écrivent des mots fictifs ; le faux fournisseur répond avec une exactitude fixée à la main ; l'administrateur est supposé toujours juste. Ces chiffres mesurent la mécanique (cascade, questions, votes, promotion, cache, plafonds), pas la qualité d'un vrai modèle ni la façon dont de vrais clients écrivent. Les tokens sont estimés à 4 caractères par token.

Pour reproduire : `cd backend && mvn -q compile exec:java@sami -Dexec.args="--seed=42 --runs=30"` avec la configuration de `application.yml` au moment de la génération.

- Graines : 42 à 71 (30 simulations par variante, moyennes ci-dessous ; même suite de phrases pour chaque variante)
- Scénario : 600 phrases par simulation, 100 par jour simulé, 80 clients ; mot exact 60 %, faute à distance 1 25 % (40 fautes possibles), forme éloignée 15 % ; clients qui se trompent 5 % ; faux fournisseur exact sur 80 % des formes éloignées ; relecture toutes les 24 h
- Confiance : accepter 0.85, confirmer 0.55, alias appris 0.90, distance 1 0.80, distance 2 0.60 ; promotion : 5 clients distincts, accord 0.80, durée PT48H, mode REVIEW
- Repli LLM : 2 appels par session et par jour, 3 mots par appel, cache exact 500 entrées pendant PT24H, budget d'entrée 800 tokens, plafond 100 appels par jour

## Résultats (moyennes par simulation)

| Variante | Sans question | Après question | Non résolues | Questions par phrase | Comprises (bonne portion) | Appels LLM | Coups de cache | Tokens par phrase | Tokens par phrase comprise | Entrées promues | Promues à tort |
|---|---|---|---|---|---|---|---|---|---|---|---|
| Règles seules | 60.2 % | 23.3 % | 16.6 % | 0.25 | 83.4 % | 0.0 | 0.0 | 0.0 | 0.0 | 0.0 | 0.0 |
| Règles + apprentissage (questions, votes, relecture) | 61.4 % | 22.1 % | 16.5 % | 0.23 | 83.5 % | 0.0 | 0.0 | 0.0 | 0.0 | 7.2 | 0.0 |
| Règles + apprentissage + repli LLM (faux fournisseur) | 61.9 % | 33.1 % | 5.0 % | 0.35 | 95.0 % | 55.5 | 31.7 | 24.6 | 25.9 | 10.9 | 0.0 |

## Le coût baisse-t-il avec l'usage ? (part de phrases lues sans question)

| Variante | Premier quart des phrases | Dernier quart |
|---|---|---|
| Règles seules | 60.5 % | 61.0 % |
| Règles + apprentissage (questions, votes, relecture) | 60.5 % | 65.0 % |
| Règles + apprentissage + repli LLM (faux fournisseur) | 60.5 % | 66.5 % |

## Limites

- Les fautes et formes éloignées sont fabriquées par des règles simples ; de vrais clients écrivent autrement.
- Le faux fournisseur n'est pas un modèle : son exactitude est un réglage, pas une mesure. Les tokens sont une estimation, pas une facture.
- L'administrateur est supposé parfait ; une relecture réelle peut se tromper ou tarder.
- Aucune de ces valeurs n'est validée : elles servent à régler les seuils, pas à promettre un résultat.
