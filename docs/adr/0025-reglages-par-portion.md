# ADR 0025 — Réglages par portion saisis à chaud dans le Paramétrage

**Statut :** Acceptée (maquette validée par Mouna le 23 déc. 2026 ; pas de capacité de vitrine par portion).

## Contexte
Les 31 portions ajoutées à la carte ont des valeurs opérationnelles par défaut simulées (stock 20, seuil 5, lot 30, délai 8 min). Mouna doit pouvoir les relire et les saisir elle-même, pour 34 portions, sans éditer `application.yml` ni redémarrer. Le stock est reconstruit depuis le journal (ADR 0002) et les réglages à chaud suivent l'ADR 0021.

## Décision
- **Cinq réglages par portion** : stock en vitrine, seuil bas (alerte « Presque vide »), taille de lot (plafond d'un lot proposé ou lancé), délai de production, durée max en vitrine (vide = réglage général). Bornes côté serveur : stock 0 à 99, seuil 0 à 30, lot 1 à 99, délai 1 à 120, durée 30 à 240. Règles entre champs : seuil bas ≤ taille de lot, et taille de lot ≥ capacité du grill de la portion (le moteur l'exige).
- **Écriture par événements** du journal en ajout seul : `PORTION_SETTING_CHANGED` (portion, champ, avant, après, compte, rôle, raison facultative), `STOCK_ADJUSTED` (recomptage : le total de la portion devient la valeur saisie, ni vente ni retrait) et `PORTION_VALIDATED` (valeurs relues telles quelles). Un enregistrement est tout ou rien ; une valeur inchangée n'écrit rien.
- **Catalogue en vigueur** : `EffectiveCatalog` rejoue ces événements par-dessus `CatalogProperties` (le fichier reste la valeur par défaut). Cuisine, caisse, vitrine et moteur passent par lui ; la politique de lancement et l'assistant se reconstruisent quand il change. **Le simulateur lit `CatalogProperties` seul** (règle 5).
- **Rôles** : lecture pour tout compte connecté, modification pour Opérateur et Administrateur. Le client ne voit jamais ces chiffres (règle 8).
- **« Validée »** : une portion l'est dès qu'une de ses valeurs a été enregistrée ou acceptée telle quelle. C'est ce qui remplace « à compléter » de la maquette : les 31 portions ont déjà une valeur par défaut, il s'agit de les faire relire.

## Conséquences
- La taille de lot est le plafond `max-batch` du fichier ; la capacité du grill (`batch-capacity`), le profil horaire et `min-stock` restent dans le fichier.
- Annuler un enregistrement remet les valeurs, mais pas le statut « validée » (le journal garde la trace des deux gestes).
- Un recomptage de stock part du total en vitrine : s'il est plus bas, on retire du bac le plus ancien ; s'il est plus haut, un bac frais est ajouté.
- Le rapport du simulateur n'est pas concerné ; il se regénère toujours à partir du fichier, après relecture des valeurs.

*Mise à jour du 23 décembre 2026 : la carte est passée de 34 à 30 portions (9 retirées ; potatoes au paprika fumé, salade rouge, salade de lentilles, omek houria et pain normal ajoutés). Les chiffres ci-dessus datent de la première version.*
