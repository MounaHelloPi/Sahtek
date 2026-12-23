# ADR 0017 — Politique de lancement : « rythme » simple par défaut, « profil + tendance » en option

**Statut :** Acceptée

## Contexte
Le moteur doit décider quand lancer un lot, en fonction de la vitesse de vente (Mouna, 18 déc. 2026), sans formule codée en dur et facile à entretenir. Deux politiques existent derrière l'interface `LaunchPolicy` :
- **« rythme »** : lance quand `restant / rythme` passe sous le délai de production plus la marge ; lot = `ceil(rythme × horizon)`, arrondi à la capacité, plafonné (FR-8, FR-9). Un seul chiffre estimé : le rythme récent.
- **« profil horaire + tendance »** : demande = `(v + pente × T/2) × T`, profil de l'heure corrigé par les ventes, pente, stock minimum, zone neutre, paliers. Plus de paramètres, et une pente estimée sur des fenêtres courtes.

Le simulateur les compare sur les mêmes graines (`docs/simulation/rapport.md`, graines 42 à 71) : portions manquées par service, 10,2 pour « rythme » (marge initiale de 5 min ; 5,3 avec la marge retenue de 10 min, voir plus bas) et 7,5 pour « profil + tendance », mais la seconde lance 44 lots par service contre 11, dépend de profils horaires qu'il faudrait tirer de vraies données (sous-estimés de moitié, elle tombe à 17,4) et peut diverger quand la pente est mal estimée.

## Décision
Critère : **préférer un algorithme simple et stable à un algorithme plus fin qui peut diverger dans ses estimations** (Mouna, 18 déc. 2026). La politique par défaut est « rythme » (`sahtek.engine.policy: rate`). « profil + tendance » reste disponible par configuration (`trend`), pour comparaison et pour plus tard si des profils réels le justifient.
- La formule de la variante est isolée dans `LinearTrendDemand`, derrière `DemandForecast` ; la politique entière est derrière `LaunchPolicy`.
- Tous les paramètres des deux politiques sont en configuration (ADR 0012).

## Valeurs retenues (Mouna, 18 déc. 2026)
Marge de sécurité de la politique « rythme » : **10 min** (`sahtek.engine.safety-margin-minutes`), fenêtre 30 min, plancher de début de service 10 min. La marge de la variante « profil + tendance » (`sahtek.engine.trend.margin-minutes`) reste à 5 min.

## Conséquences
- Un seul chiffre estimé en production : le rythme, moyenne sur une fenêtre configurable. Facile à expliquer à la cuisine (« rupture dans ~N min »).
- Dérive bornée par construction : le lot est plafonné (`max-batch`), l'estimation est lissée sur la fenêtre, et le rythme retombe seul dès que les ventes baissent.
- Avec la marge de 10 min, le scénario simulé donne 5,3 portions manquées par service (graines 42 à 71), contre 7,5 pour « profil + tendance » (marge 5 min) ; le stock moyen est de 76 contre 38, ce qui est le prix de la simplicité.
- Changer de politique ne touche ni la cuisine, ni le journal, ni les écrans.

## Sensibilité mesurée (graines 42 à 71, `docs/simulation/rapport.md`)
- Lecture des stocks moyens : le rapport additionne aussi les 27 portions du catalogue que le simulateur ne tire pas (stock par défaut simulé, jamais vendu), soit environ 540 portions constantes. Les stocks cités dans cet ADR sont ceux du rapport moins ce décalage (par exemple 615,6 − 540 ≈ 76 pour « rythme » et 578,0 − 540 ≈ 38 pour « profil + tendance »). Seuls les écarts entre variantes ont un sens ; le décalage dépend du catalogue et sera à recalculer quand les valeurs des 27 portions non tirées seront validées.
- Marge : la plus efficace. À fenêtre 30 min, marge 0 / 5 / 10 min donnent 24,5 / 10,2 / 5,3 portions manquées par service, pour un stock moyen de 54 / 66 / 76.
- Fenêtre : la raccourcir réduit les manques mais coûte plus de stock (marge 5 min : fenêtre 10 min → 5,3 manquées et 94 en stock moyen, contre 10,2 et 66 à 30 min). À manques égaux, augmenter la marge coûte moins de stock que raccourcir la fenêtre, et garde un rythme moins sensible au bruit.
- Correction de début de service (division par le temps écoulé, plancher `rate-min-window-minutes`) : effet faible dans ce scénario, car le rush commence après la première demi-heure : 5,3 / 4,6 / 5,3 / 5,5 portions manquées pour un plancher de 1 / 5 / 10 / 30 min. Un plancher de 1 min ne réduit pas les manques et gonfle le stock (93 contre 76 à 10 min) : trop réactif. Plancher de 10 min conservé.
- Limite : la demande simulée monte en marche d'escalier au début du rush, ce qui favorise les fenêtres courtes ; une montée progressive les favoriserait moins.

## Questions ouvertes
- Réserves de la variante, à lever avant tout changement de défaut : origine des profils horaires (historique du journal ou saisie du chef), limite de lots simultanés par plat (mesurée le 23 déc. dans le simulateur, valeurs à valider ; voir `docs/simulation/rapport.md`), valeurs des poids, de la zone neutre et des paliers.
- Fenêtre (30 min) et marge (10 min) : hypothèses validées par Mouna sur le simulateur, à revoir avec de vraies ventes.
