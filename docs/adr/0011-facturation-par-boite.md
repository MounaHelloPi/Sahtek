# ADR 0011 — Emballage et livraison facturés par boîte

**Statut :** Acceptée

## Contexte
Des collègues commandent ensemble et doivent se répartir l'addition au centime près (FR-34). La gestion de l'emballage (design, stock) est hors périmètre de cette version ; en revanche son **coût par boîte** est dans le périmètre (FR-32, FR-34).

## Décision
- Emballage facturé par boîte remplie (exemple 0,60 DT, en configuration), sans ligne globale ; les boîtes vides ne sont pas facturées (FR-32).
- Sous-total par boîte, emballage compris ; la somme des sous-totaux égale le total (FR-34).
- Livraison : montant configurable (4,00 DT par défaut), compté une fois par commande ; avec plusieurs boîtes, partagé à parts égales, calcul en millimes, reste aux premières boîtes (FR-41). À emporter : gratuit (FR-42).

## Conséquences
- Arrondi déterministe : la somme des parts est toujours égale au total.
- Montants affichés avec 3 décimales seulement s'il y a des millimes.
- Le stock d'emballages côté cuisine est hors de ce stade (FR-32).

## Questions ouvertes
- Le libellé « emballage » du § 2 de `SPEC.md` (hors périmètre) est ambigu face à FR-32 : il vise la gestion de l'emballage (design, stock), pas sa facturation. Reformulé dans `SPEC.md` § 2 et `CLAUDE.md` (décision de Mouna, 16 déc. 2026 : pas de gestion d'emballage, facturation conservée).
- TVA et règles d'arrondi légales : non traitées (paiement simulé).
