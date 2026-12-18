# Rapport du simulateur

> Données simulées. Ces chiffres viennent du simulateur avec la graine et la configuration ci-dessous ; volume de commandes, popularité, profils horaires et réactivité de la cuisine sont des hypothèses.

Pour reproduire : `cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30"` avec la configuration de `application.yml` au moment de la génération.

- Graines : 42 à 71 (30 simulations par mode, moyennes ci-dessous)
- Service : 180 min à partir de 2027-01-04T10:00:00Z ; 20 commandes/h hors rush, 50/h entre les minutes 60 et 120 ; 3 portions par commande ; réaction de la cuisine 2 min
- Popularité : {escalope=0.4, boulgour=0.35, mechouia=0.25}
- Moteur actuel (rythme) : fenêtre 30 min, marge 5 min, horizon de lot 30 min
- Moteur profil + tendance : fuseau Africa/Tunis, marge 5 min, fenêtre 30 min, poids des ventes observées 0.50, poids de la pente 1.00, zone neutre 2 portions, paliers [4, 6, 8, 12]

## Portions

| Portion | Stock initial | Seuil baseline | Lot baseline | Cuisson (min) | Capacité de lot | Lot max | Stock minimum | Profil horaire (portions/min) |
|---|---|---|---|---|---|---|---|---|
| escalope | 30 | 8 | 12 | 10 | 6 | 48 | 4 | {11=0.4, 12=1.0, 13=0.4, 14=0.4} |
| boulgour | 40 | 10 | 20 | 8 | 10 | 60 | 5 | {11=0.35, 12=0.875, 13=0.35, 14=0.35} |
| mechouia | 25 | 6 | 10 | 5 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |

## Résultats (moyennes par service)

| Variante | Demandées | Vendues | Manquées | Part manquée | Ruptures | Minutes à zéro | Lots | Produites | Stock moyen | Stock en fin de service |
|---|---|---|---|---|---|---|---|---|---|---|
| Baseline : alerte à N restantes | 277.0 | 257.0 | 20.0 | 7.2 % | 5.5 | 23.3 | 15.8 | 208.9 | 40.7 | 36.7 |
| Moteur actuel : rythme récent | 277.0 | 266.8 | 10.2 | 3.7 % | 3.4 | 14.3 | 10.6 | 249.4 | 66.0 | 71.5 |
| Moteur profil horaire + tendance | 277.0 | 269.5 | 7.5 | 2.7 % | 3.8 | 9.8 | 44.4 | 206.5 | 38.0 | 21.5 |
| Profil + tendance, profil faussé × 0.5 | 277.0 | 259.6 | 17.4 | 6.3 % | 7.2 | 21.6 | 42.5 | 193.5 | 34.1 | 18.7 |
| Profil + tendance, profil faussé × 1.5 | 277.0 | 273.4 | 3.6 | 1.3 % | 1.7 | 4.3 | 45.2 | 215.0 | 42.6 | 26.5 |

## Comparaisons appariées (portions manquées, même demande pour chaque graine)

- **Moteur actuel : rythme récent** contre **Baseline : alerte à N restantes** : mieux sur 26 graines, à égalité sur 0, moins bien sur 4
- **Moteur profil horaire + tendance** contre **Baseline : alerte à N restantes** : mieux sur 29 graines, à égalité sur 0, moins bien sur 1
- **Moteur profil horaire + tendance** contre **Moteur actuel : rythme récent** : mieux sur 20 graines, à égalité sur 0, moins bien sur 10

## Limites

- Mode « moteur + assistant à règles » : pas encore simulé (tranche 5).
- Gaspillage : non mesuré (durée de qualité en vitrine pas encore simulée) ; « stock prêt en fin de service » n'est qu'un indicateur de surproduction.
- Temps d'attente de préparation : non mesuré.
- Les profils horaires configurés reproduisent la demande simulée : la variante profil + tendance les connaît à l'avance. Les lignes « profil faussé » mesurent ce que devient la politique quand ce profil est faux.
- Les volumes, la popularité et les délais sont des hypothèses, pas des mesures.
