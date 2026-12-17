# Rapport du simulateur

> Données simulées. Ces chiffres viennent du simulateur avec la graine et la configuration ci-dessous ; volume de commandes, popularité et réactivité de la cuisine sont des hypothèses.

Pour reproduire : `cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30"` avec la configuration de `application.yml` au moment de la génération.

- Graines : 42 à 71 (30 simulations par mode, moyennes ci-dessous)
- Service : 180 min à partir de 2027-01-04T11:00:00Z ; 20 commandes/h hors rush, 50/h entre les minutes 60 et 120 ; 3 portions par commande ; réaction de la cuisine 2 min
- Popularité : {escalope=0.4, boulgour=0.35, mechouia=0.25}
- Moteur : fenêtre de rythme 30 min, marge 5 min, horizon de lot 30 min

## Portions

| Portion | Stock initial | Seuil baseline | Lot baseline | Délai de production (min) | Capacité de lot | Lot max |
|---|---|---|---|---|---|---|
| escalope | 30 | 8 | 12 | 10 | 6 | 48 |
| boulgour | 40 | 10 | 20 | 8 | 10 | 60 |
| mechouia | 25 | 6 | 10 | 5 | 5 | 30 |

## Résultats (moyennes par service)

| Mode | Portions demandées | Vendues | Manquées | Part manquée | Ruptures | Minutes à zéro | Lots lancés | Portions produites | Stock prêt en fin de service |
|---|---|---|---|---|---|---|---|---|---|
| BASELINE | 277.0 | 257.0 | 20.0 | 7.2 % | 5.5 | 23.3 | 15.8 | 208.9 | 36.7 |
| ENGINE | 277.0 | 266.8 | 10.2 | 3.7 % | 3.4 | 14.3 | 10.6 | 249.4 | 71.5 |

Comparaison appariée sur les portions manquées, même demande pour chaque graine : le moteur fait mieux sur 26 graines, à égalité sur 0, moins bien sur 4.

## Limites

- Mode « moteur + assistant à règles » : pas encore simulé (tranche 5).
- Gaspillage : non mesuré (durée de qualité en vitrine pas encore simulée) ; « stock prêt en fin de service » n'est qu'un indicateur de surproduction.
- Temps d'attente de préparation : non mesuré.
- Les volumes, la popularité et les délais sont des hypothèses, pas des mesures.
