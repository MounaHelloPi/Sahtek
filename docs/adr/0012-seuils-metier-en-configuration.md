# ADR 0012 — Seuils métier en configuration

**Statut :** Acceptée

## Contexte
Durée max en vitrine, délai de production, marge, capacité des lots, prix, portions : ces valeurs sont des hypothèses simulées, à ajuster et à valider (SPEC § 7, § 11). Les métriques doivent toujours être rapportées avec graine, scénario et configuration (SPEC § 8).

## Décision
Aucun seuil métier en dur dans le code ni dans l'UI : tout vient de la configuration (par composant et globale). Les valeurs nutritionnelles (protéines, IG) sont indicatives, en configuration, à valider par un nutritionniste.

## Conséquences
- Le simulateur peut rejouer une même graine avec des configurations différentes.
- Pas de chiffre inventé : un rapport cite la graine et la configuration qui l'ont produit.
- Le catalogue pilote l'UI (12 portions aujourd'hui, 40 sans refonte, FR-28).

## Questions ouvertes
- Valeurs réelles (durée de cuisson, capacité de lot, volume au rush, réserve chaude) : listées dans `SPEC.md` § 12, non tranchées.
