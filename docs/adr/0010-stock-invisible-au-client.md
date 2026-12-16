# ADR 0010 — Le client ne voit jamais le stock

**Statut :** Acceptée

## Contexte
Afficher des quantités (« plus que N ») est une information interne ; seul le chef doit voir les chiffres (FR-24). L'assistant de commande ne doit pas non plus les révéler (FR-40).

## Décision
L'interface client n'affiche aucun chiffre de stock : seulement « + Ajouter » ou « Bientôt de retour ». L'API publique n'expose pas les quantités. Les quantités de portion (« 200 g », FR-25) sont une donnée de catalogue, distincte du stock.

## Conséquences
- Deux projections séparées : disponibilité publique (booléenne) et stock détaillé (cuisine).
- Les tests de l'API publique doivent vérifier l'absence de quantités.
- Une quantité partielle est annoncée comme « je n'en ai pas assez pour tout, j'en ai mis N » sans montrer le stock.

## Questions ouvertes
- Aucune.
