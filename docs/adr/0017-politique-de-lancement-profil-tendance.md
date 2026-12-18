# ADR 0017 — Politique de lancement « profil horaire + tendance » par défaut

**Statut :** Acceptée

## Contexte
La première politique du moteur (« rythme ») lance un lot quand `restant / rythme` passe sous le délai de production plus la marge (FR-8), avec un lot de `ceil(rythme × horizon)` (FR-9). Mouna veut que le temps avant rupture dépende de la vitesse de vente, sans formule codée en dur et facile à entretenir (18 déc. 2026). Le simulateur a comparé les deux politiques sur les mêmes graines (`docs/simulation/rapport.md`, graines 42 à 71) : portions manquées 10,2 par service pour « rythme », 7,5 pour « profil + tendance », avec un stock moyen presque deux fois plus bas.

## Décision
La politique par défaut est « profil horaire + tendance » (`sahtek.engine.policy: trend`). Le profil horaire de chaque plat donne la base, les ventes observées la corrigent, la pente prolonge la tendance : demande = `(v + pente × T/2) × T`, avec `T` = cuisson du plat + marge. On lance quand `stock prêt + en cuisson − demande` passe sous le stock minimum du plat ; une zone neutre évite de relancer un lot quand un autre est déjà en route ; le lot est arrondi à un palier (4, 6, 8, 12).
- La formule est isolée dans `LinearTrendDemand`, derrière l'interface `DemandForecast` ; la politique entière est derrière `LaunchPolicy`. La politique « rythme » reste disponible (`rate`) et sert de point de comparaison.
- Tous les paramètres sont en configuration (`sahtek.engine.trend`, et par plat `min-stock` et `hourly-profile`), conformément à l'ADR 0012.

## Conséquences
- FR-8 et FR-9 de la SPEC décrivent désormais cette politique ; l'ancienne reste une variante.
- Un lot est lancé plus souvent (44 lots par service simulé contre 11) à cause des petits paliers.
- Changer de politique ou de formule ne touche ni la cuisine, ni le journal, ni les écrans.

## Réserves
- Les profils horaires du simulateur reproduisent exactement la demande simulée. Avec un profil sous-estimé de moitié, la politique tombe à 17,4 portions manquées, contre 20,0 pour la baseline. Les profils réels devront venir de vraies données de vente.
- La charge de travail de la cuisine n'est pas mesurée : le simulateur ne limite pas encore le nombre de lots simultanés (capacité du grill).
- Gaspillage et temps d'attente ne sont pas mesurés.

## Questions ouvertes
- Origine des profils horaires en production (historique du journal ou saisie du chef).
- Limite de lots simultanés par plat et par service, à ajouter au simulateur.
- Valeurs des poids (ventes observées, pente), de la zone neutre et des paliers : hypothèses à valider.
