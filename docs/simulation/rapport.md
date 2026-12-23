# Rapport du simulateur

> Données simulées. Ces chiffres viennent du simulateur avec la graine et la configuration ci-dessous ; volume de commandes, popularité, profils horaires et réactivité de la cuisine sont des hypothèses.

Pour reproduire : `cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30"` avec la configuration de `application.yml` au moment de la génération.

- Graines : 42 à 71 (30 simulations par mode, moyennes ci-dessous)
- Service : 180 min à partir de 2027-01-04T10:00:00Z ; 20 commandes/h hors rush, 50/h entre les minutes 60 et 120 ; 3 portions par commande ; réaction de la cuisine 2 min
- Popularité : {escalope=0.4, boulgour=0.35, mechouia=0.25, poulet=0.0, thon=0.0, saute=0.0, vapeur=0.0, chak=0.0, quinoa=0.0, complet=0.0, sans=0.0, riz=0.0, merguez=0.0, donut=0.0, kefta=0.0, dinde=0.0, saumon=0.0, crevettes=0.0, oeufs=0.0, poisson=0.0, tofu=0.0, falafel=0.0, brochpoulet=0.0, brochagneau=0.0, boulettes=0.0, grecque=0.0, houmous=0.0, tzatziki=0.0, lentilles=0.0, poischiches=0.0, harico=0.0, saltun=0.0, salcarot=0.0, salverte=0.0}
- Grill : portions [escalope, mechouia], sans limite de lots simultanés ; durée de qualité en vitrine 120 min (surcharges {}), au-delà la portion est jetée
- Moteur actuel (rythme) : fenêtre 30 min (plancher de début de service 10 min), marge 10 min, horizon de lot 30 min
- Moteur profil + tendance : fuseau Africa/Tunis, marge 5 min, fenêtre 30 min, poids des ventes observées 0.50, poids de la pente 1.00, zone neutre 2 portions, paliers [4, 6, 8, 12]

## Portions

| Portion | Stock initial | Seuil baseline | Lot baseline | Cuisson (min) | Capacité de lot | Lot max | Stock minimum | Profil horaire (portions/min) |
|---|---|---|---|---|---|---|---|---|
| escalope | 30 | 8 | 12 | 10 | 6 | 48 | 4 | {11=0.4, 12=1.0, 13=0.4, 14=0.4} |
| boulgour | 40 | 10 | 20 | 8 | 10 | 60 | 5 | {11=0.35, 12=0.875, 13=0.35, 14=0.35} |
| mechouia | 25 | 6 | 10 | 5 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| poulet | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| thon | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| saute | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| vapeur | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| chak | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| quinoa | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| complet | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| sans | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| riz | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| merguez | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| donut | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| kefta | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| dinde | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| saumon | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| crevettes | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| oeufs | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| poisson | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| tofu | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| falafel | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| brochpoulet | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| brochagneau | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| boulettes | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| grecque | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| houmous | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| tzatziki | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| lentilles | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| poischiches | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| harico | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| saltun | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| salcarot | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |
| salverte | 20 | 5 | 10 | 8 | 5 | 30 | 3 | {11=0.25, 12=0.625, 13=0.25, 14=0.25} |

## Résultats (moyennes par service)

| Variante | Demandées | Vendues | Manquées | Part manquée | Ruptures | Minutes à zéro | Lots | Produites | Stock moyen | Stock en fin de service | Jetées (qualité) | Restes à la fermeture |
|---|---|---|---|---|---|---|---|---|---|---|---|---|
| Baseline : alerte à N restantes | 277.0 | 257.0 | 20.0 | 7.2 % | 5.5 | 23.3 | 15.8 | 208.9 | 660.7 | 656.7 | 0.0 | 36.7 |
| Moteur actuel : rythme récent | 277.0 | 271.7 | 5.3 | 1.9 % | 1.9 | 7.2 | 11.0 | 261.6 | 695.6 | 698.3 | 1.1 | 78.3 |
| Moteur profil horaire + tendance | 277.0 | 269.5 | 7.5 | 2.7 % | 3.8 | 9.8 | 44.4 | 206.5 | 658.0 | 641.5 | 0.0 | 21.5 |
| Moteur + assistant à règles | 277.0 | 269.4 | 7.6 | 2.8 % | 3.4 | 8.8 | 43.2 | 207.1 | 660.3 | 643.0 | 0.0 | 23.0 |
| Profil + tendance, profil faussé × 0.5 | 277.0 | 259.6 | 17.4 | 6.3 % | 7.2 | 21.6 | 42.5 | 193.5 | 654.1 | 638.7 | 0.0 | 18.7 |
| Assistant à règles, profil faussé × 0.5 | 277.0 | 265.9 | 11.1 | 4.0 % | 4.4 | 12.0 | 42.7 | 203.9 | 659.4 | 643.2 | 0.0 | 23.2 |
| Profil + tendance, profil faussé × 1.5 | 277.0 | 273.4 | 3.6 | 1.3 % | 1.7 | 4.3 | 45.2 | 215.0 | 662.6 | 646.5 | 0.0 | 26.5 |
| Assistant à règles, profil faussé × 1.5 | 277.0 | 270.1 | 6.9 | 2.5 % | 2.8 | 8.1 | 42.9 | 211.2 | 662.6 | 645.7 | 0.0 | 25.7 |

## Comparaisons appariées (portions manquées, même demande pour chaque graine)

- **Moteur actuel : rythme récent** contre **Baseline : alerte à N restantes** : mieux sur 30 graines, à égalité sur 0, moins bien sur 0
- **Moteur profil horaire + tendance** contre **Baseline : alerte à N restantes** : mieux sur 29 graines, à égalité sur 0, moins bien sur 1
- **Moteur profil horaire + tendance** contre **Moteur actuel : rythme récent** : mieux sur 9 graines, à égalité sur 4, moins bien sur 17
- **Moteur + assistant à règles** contre **Moteur profil horaire + tendance** : mieux sur 9 graines, à égalité sur 13, moins bien sur 8
- **Assistant à règles, profil faussé × 0.5** contre **Profil + tendance, profil faussé × 0.5** : mieux sur 28 graines, à égalité sur 2, moins bien sur 0
- **Assistant à règles, profil faussé × 1.5** contre **Profil + tendance, profil faussé × 1.5** : mieux sur 1 graines, à égalité sur 9, moins bien sur 20

## Sensibilité de la politique « rythme » à la fenêtre et à la marge

Plancher de début de service fixé à la valeur de la configuration ; mêmes graines que ci-dessus.

| Fenêtre (min) | Marge (min) | Manquées | Part manquée | Minutes à zéro | Lots | Stock moyen | Stock en fin de service |
|---|---|---|---|---|---|---|---|
| 10 | 0 | 13.2 | 4.8 % | 17.5 | 8.4 | 698.6 | 703.7 |
| 10 | 5 | 5.3 | 1.9 % | 6.2 | 9.2 | 714.2 | 726.3 |
| 10 | 10 | 2.9 | 1.1 % | 3.2 | 9.6 | 726.2 | 737.4 |
| 20 | 0 | 19.6 | 7.1 % | 23.8 | 9.0 | 685.1 | 684.7 |
| 20 | 5 | 8.3 | 3.0 % | 10.4 | 9.7 | 697.3 | 703.4 |
| 20 | 10 | 4.6 | 1.7 % | 5.7 | 10.6 | 708.3 | 715.7 |
| 30 | 0 | 24.5 | 8.8 % | 32.0 | 9.2 | 674.5 | 667.0 |
| 30 | 5 | 10.2 | 3.7 % | 14.3 | 10.6 | 686.0 | 691.0 |
| 30 | 10 | 5.3 | 1.9 % | 7.2 | 11.0 | 695.6 | 698.3 |
| 45 | 0 | 28.6 | 10.3 % | 37.5 | 9.5 | 669.2 | 660.5 |
| 45 | 5 | 14.7 | 5.3 % | 19.1 | 10.5 | 678.0 | 676.9 |
| 45 | 10 | 7.5 | 2.7 % | 9.7 | 11.4 | 687.5 | 687.4 |
| 60 | 0 | 32.2 | 11.6 % | 41.2 | 10.1 | 666.3 | 661.0 |
| 60 | 5 | 17.0 | 6.1 % | 21.6 | 10.7 | 672.8 | 668.6 |
| 60 | 10 | 8.2 | 3.0 % | 10.3 | 11.5 | 682.5 | 682.5 |

## Correction de début de service (plancher de la fenêtre)

Un plancher égal à la fenêtre désactive la correction (comportement d'origine).

| Plancher (min) | Manquées | Part manquée | Minutes à zéro | Lots | Stock moyen | Stock en fin de service |
|---|---|---|---|---|---|---|
| 1 | 5.3 | 1.9 % | 8.3 | 10.0 | 712.7 | 692.4 |
| 5 | 4.6 | 1.7 % | 6.7 | 10.9 | 697.7 | 697.3 |
| 10 | 5.3 | 1.9 % | 7.2 | 11.0 | 695.6 | 698.3 |
| 30 | 5.5 | 2.0 % | 7.1 | 11.0 | 694.4 | 697.9 |

## Sensibilité de l'assistant au seuil d'écart

Portions manquées moyennes par service, selon le facteur appliqué au profil horaire (× 1.0 = profil juste). Référence : politique profil + tendance sans règle.

| Seuil d'écart | Profil × 1.0 | Profil × 0.5 | Profil × 1.5 | 
|---|---|---|---|
| Référence : profil + tendance | 7.5 | 17.4 | 3.6 | 
| 10 % | 10.4 | 10.6 | 10.7 | 
| 25 % | 9.7 | 10.5 | 10.5 | 
| 50 % | 7.6 | 11.1 | 6.9 | 
| 100 % | 7.1 | 14.0 | 3.6 | 
| 200 % | 7.4 | 15.9 | 3.6 | 

## Limite de lots simultanés au grill, gaspillage et attente

Limite = nombre de lots que le grill cuit en même temps (« illimité » : comportement d'origine). Un lot qui trouve le grill plein attend une place ; le moteur ne connaît pas cette file et compte la cuisson nominale. Gaspillage = portions jetées en cours de service (durée de qualité dépassée) et restes à la fermeture, pour les portions vendues. Attente = minutes que les lots passent à attendre le grill (moyenne par lot lancé). Mêmes graines que ci-dessus.

| Limite | Politique | Manquées | Part manquée | Minutes à zéro | Jetées (qualité) | Restes à la fermeture | Lots | Lots retardés | Attente moyenne par lot (min) | Plus longue attente (min) |
|---|---|---|---|---|---|---|---|---|---|---|
| illimité | Baseline : alerte à N restantes | 20.0 | 7.2 % | 23.3 | 0.0 | 36.7 | 15.8 | 0.0 | 0.00 | 0.0 |
| illimité | Moteur actuel : rythme récent | 5.3 | 1.9 % | 7.2 | 1.1 | 78.3 | 11.0 | 0.0 | 0.00 | 0.0 |
| illimité | Moteur profil horaire + tendance | 7.5 | 2.7 % | 9.8 | 0.0 | 21.5 | 44.4 | 0.0 | 0.00 | 0.0 |
| 3 | Baseline : alerte à N restantes | 20.0 | 7.2 % | 23.3 | 0.0 | 36.7 | 15.8 | 0.0 | 0.00 | 0.0 |
| 3 | Moteur actuel : rythme récent | 5.3 | 1.9 % | 7.2 | 1.1 | 78.3 | 11.0 | 0.1 | 0.02 | 0.2 |
| 3 | Moteur profil horaire + tendance | 10.3 | 3.7 % | 14.1 | 0.0 | 21.2 | 43.7 | 10.2 | 0.90 | 7.5 |
| 2 | Baseline : alerte à N restantes | 20.0 | 7.2 % | 23.3 | 0.0 | 36.7 | 15.8 | 0.0 | 0.00 | 0.0 |
| 2 | Moteur actuel : rythme récent | 5.6 | 2.0 % | 7.9 | 1.1 | 78.2 | 11.0 | 1.1 | 0.36 | 2.7 |
| 2 | Moteur profil horaire + tendance | 23.3 | 8.4 % | 36.4 | 0.0 | 20.2 | 41.0 | 16.4 | 3.26 | 16.6 |
| 1 | Baseline : alerte à N restantes | 24.5 | 8.8 % | 31.9 | 0.0 | 36.4 | 15.3 | 4.2 | 1.20 | 8.0 |
| 1 | Moteur actuel : rythme récent | 9.5 | 3.4 % | 14.5 | 1.1 | 73.6 | 11.0 | 4.0 | 3.29 | 12.8 |
| 1 | Moteur profil horaire + tendance | 60.7 | 21.9 % | 101.0 | 0.0 | 14.8 | 32.5 | 16.1 | 10.50 | 39.8 |

## Limites

- Assistant à règles (ADR 0013) : base observée si l'écart au profil dépasse 50 % (hypothèse à valider). Appels à un LLM : 0 ; tokens : 0 ; part des décisions prises sans LLM : 100 % (ADR 0015).
- Les colonnes « Stock moyen » et « Stock en fin de service » additionnent aussi les portions du catalogue que le simulateur ne tire pas (stock par défaut simulé, jamais vendu) : comparer les variantes entre elles, pas ces chiffres à ceux des anciens rapports.
- Gaspillage : mesuré seulement pour les portions vendues par le scénario ; tout reste à la fermeture est compté comme jeté (hypothèse), et une portion plus vieille que la durée de qualité est retirée de la vitrine (elle ne se vend plus). « Stock en fin de service » reste un indicateur de surproduction sur tout le catalogue.
- Attente : seule l'attente d'un lot pour une place au grill est mesurée ; l'attente d'un client n'est pas simulée (le client voit « Bientôt de retour », minutes à zéro).
- Grill : les portions qui l'utilisent et la limite sont des hypothèses, pas des mesures du restaurant.
- Les profils horaires configurés reproduisent la demande simulée : la variante profil + tendance les connaît à l'avance. Les lignes « profil faussé » mesurent ce que devient la politique quand ce profil est faux.
- Les volumes, la popularité et les délais sont des hypothèses, pas des mesures.
