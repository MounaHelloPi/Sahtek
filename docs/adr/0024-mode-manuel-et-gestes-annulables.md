# ADR 0024 — Mode manuel de la cuisine et gestes annulables

**Statut :** Acceptée (maquette « le passe » validée par Mouna le 23 déc. 2026, qui a aussi tranché : raison facultative, imprévus accessibles à tout moment).

## Contexte
FR-20 demande un mode manuel (rythme attendu, taille de lot, décisions d'exception). Le journal est en ajout seul (ADR 0002) : une annulation ne peut pas effacer un événement. L'assistant à règles du moteur (tranche 5) n'existe pas encore.

## Décision
- **Tout est un événement** du journal : `KITCHEN_MODE_CHANGED`, `DEMAND_ADJUSTED`, `PORTION_CLOSED`, `PORTION_REOPENED`, `DECISION_REASON_ADDED`. Le mode (manuel par défaut), le rythme et les portions fermées se rejouent depuis le journal.
- **Rythme attendu** : un facteur (×0,5 à ×2,0, bornes et durée max en configuration, `sahtek.kitchen-control`) qui multiplie le rythme estimé par la politique de lancement, via `LaunchInput.demandFactor` (le moteur reste du calcul pur). Il expire seul : l'horloge injectée compare l'heure de fin, aucun événement de fin n'est écrit. Le simulateur ne l'utilise pas (facteur 1).
- **Fermer / substituer** : la portion devient indisponible au client (« Bientôt de retour », jamais de chiffre) sans toucher au stock, et ne donne plus d'alerte « à lancer ». Une commande qui la contient est refusée comme une rupture.
- **Annuler** : un geste s'annule pendant `undo-seconds` (10 s, pour les 8 s affichées plus le réseau) par un **événement compensatoire** qui porte `undoes` (id du geste annulé) : `BATCH_CANCELLED`, `BATCH_REOPENED`, `STOCK_RESTORED`, ou l'événement inverse (mode, rythme, fermeture). Un geste ne s'annule qu'une fois ; « Prête » ne s'annule que si les portions du lot ne sont pas déjà vendues ou retirées.
- **Raison** : facultative, ajoutée après coup en une touche (200 caractères au plus), jamais exigée.
- **Mode assistant** : tant que `AgentRecommender` n'existe pas, il se limite au bouton unique « Lancer N portions » (proposition du moteur). Le mode ne change aucune règle du moteur.
- **Droits** (vérifiés côté serveur) : lancer, prête, retirer, annuler ces gestes : Cuisine ; mode, rythme, fermer, substituer : Opérateur.
- Un lot lancé avec une taille différente de la proposition du moteur est noté au journal des changements (`suggested` à côté de `quantity`).

## Conséquences
- Le journal grossit un peu (un événement par geste et par annulation) ; la lecture reste un rejeu complet, comme pour le stock.
- Le délai d'annulation est un réglage de fichier, pas à chaud.
- Aucune dépendance nouvelle entre modules : `catalogstock` porte les fermetures (lues par `orders` et `kitchen`), `kitchen` porte le mode et le rythme.
