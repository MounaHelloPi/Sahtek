# Maquettes

Maquettes interactives du parcours client et de l'écran cuisine. **Données simulées** : prix, stock, valeurs nutritionnelles et délais sont des exemples.

## Captures

| Entrée | Vitrine | Caisse |
|---|---|---|
| ![Entrée](captures/1-entree.png) | ![Vitrine](captures/2-vitrine.png) | ![Caisse](captures/3-caisse.png) |

**Cuisine (backoffice)**

![Cuisine](captures/4-cuisine.png)

## Sources (`maquette/`)

Fichiers `.dc.html` produits avec Claude Design. Ils ne s'ouvrent pas seuls dans un navigateur : ils ont besoin du moteur de l'éditeur (`support.js`). Ils servent de référence pour l'implémentation React.

| Fichier | Contenu |
|---|---|
| `Main.dc.html` | Scène complète : entrée, vitrine, tapis roulant, chat de Sami, caisse ; mouvements de la vitrine décrits dans `SPEC.md` FR-44 |
| `Entree.dc.html`, `Caisse.dc.html` | Même scène, ouverte sur l'entrée ou la caisse |
| `Chef.dc.html` | Écran cuisine : lots à lancer, vitrine triée par priorité, commandes par boîte (livraison ou à emporter), demande prévue |
| `Emballage.dc.html`, `SacCarton.dc.html` | Emballage (ancienne version, à mettre à jour : une boîte par personne) |
| `canvas.json` | Disposition des écrans dans l'éditeur |

## À vérifier avant de rendre le dépôt public

- `Main.dc.html` contient un court extrait de bruits de pas (talons), tiré d'un enregistrement de banque de sons : vérifier que sa licence autorise la diffusion.
