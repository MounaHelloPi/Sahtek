# ADR 0017 — Politique de lancement : « rythme » simple par défaut, « profil + tendance » en option

**Statut :** Acceptée

## Contexte
Le moteur doit décider quand lancer un lot, en fonction de la vitesse de vente (Mouna, 18 déc. 2026), sans formule codée en dur et facile à entretenir. Deux politiques existent derrière l'interface `LaunchPolicy` :
- **« rythme »** : lance quand `restant / rythme` passe sous le délai de production plus la marge ; lot = `ceil(rythme × horizon)`, arrondi à la capacité, plafonné (FR-8, FR-9). Un seul chiffre estimé : le rythme récent.
- **« profil horaire + tendance »** : demande = `(v + pente × T/2) × T`, profil de l'heure corrigé par les ventes, pente, stock minimum, zone neutre, paliers. Plus de paramètres, et une pente estimée sur des fenêtres courtes.

Le simulateur les compare sur les mêmes graines (`docs/simulation/rapport.md`, graines 42 à 71) : portions manquées par service, 10,2 pour « rythme » et 7,5 pour « profil + tendance », mais la seconde lance 44 lots par service contre 11, dépend de profils horaires qu'il faudrait tirer de vraies données (sous-estimés de moitié, elle tombe à 17,4) et peut diverger quand la pente est mal estimée.

## Décision
Critère : **préférer un algorithme simple et stable à un algorithme plus fin qui peut diverger dans ses estimations** (Mouna, 18 déc. 2026). La politique par défaut est « rythme » (`sahtek.engine.policy: rate`). « profil + tendance » reste disponible par configuration (`trend`), pour comparaison et pour plus tard si des profils réels le justifient.
- La formule de la variante est isolée dans `LinearTrendDemand`, derrière `DemandForecast` ; la politique entière est derrière `LaunchPolicy`.
- Tous les paramètres des deux politiques sont en configuration (ADR 0012).

## Conséquences
- Un seul chiffre estimé en production : le rythme, moyenne sur une fenêtre configurable. Facile à expliquer à la cuisine (« rupture dans ~N min »).
- Dérive bornée par construction : le lot est plafonné (`max-batch`), l'estimation est lissée sur la fenêtre, et le rythme retombe seul dès que les ventes baissent.
- On accepte 10,2 portions manquées par service au lieu de 7,5 dans le scénario simulé, avec un stock plus élevé (66 contre 38 en moyenne).
- Changer de politique ne touche ni la cuisine, ni le journal, ni les écrans.

## Questions ouvertes
- Réserves de la variante, à lever avant tout changement de défaut : origine des profils horaires (historique du journal ou saisie du chef), limite de lots simultanés par plat dans le simulateur, valeurs des poids, de la zone neutre et des paliers.
- Sensibilité de « rythme » à la fenêtre et à la marge : à mesurer sur le simulateur avant de fixer les valeurs.
