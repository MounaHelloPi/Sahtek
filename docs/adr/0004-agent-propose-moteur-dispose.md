# ADR 0004 — Agent en proposition seule, validation par le moteur

**Statut :** Acceptée

## Contexte
Un LLM peut se tromper ou être indisponible ; la cuisine ne doit jamais dépendre de lui pour une action (FR-17, FR-18). Ce n'est pas un outil de sécurité alimentaire.

## Décision
L'agent n'écrit que dans la table `proposals` (ajustement de prévision, taille de lot, explication). Le moteur valide chaque proposition par des garde-fous avant toute action. Même principe pour l'assistant de commande : il propose, le client confirme (FR-35).

## Conséquences
- Aucun accès en écriture direct de l'agent au stock ni aux lots.
- Les garde-fous sont du code déterministe, testé unitairement (NFR-2).
- Une proposition refusée doit rester visible (traçabilité), ce qui alimente le rapport honnête sur l'utilité de l'agent.

## Questions ouvertes
- Liste précise des garde-fous et leurs bornes : à définir (paramètres métier, à valider).
