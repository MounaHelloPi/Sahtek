# Maquettes

Maquettes interactives du parcours client et de l'écran cuisine. **Données simulées** : prix, stock, valeurs nutritionnelles et délais sont des exemples.

## Captures

| Entrée | Vitrine | Caisse |
|---|---|---|
| ![Entrée](captures/1-entree.png) | ![Vitrine](captures/2-vitrine.png) | ![Caisse](captures/3-caisse.png) |

**Cuisine (backoffice)**

![Cuisine](captures/4-cuisine.png)

## Page autonome (`standalone/vitrine.html`)

La scène de `Main.dc.html` dans une seule page HTML, ouverte sur l'entrée, qui s'ouvre dans n'importe quel navigateur (double-clic, sans serveur ni éditeur). Aucune commande réelle, **données simulées** ; la page le rappelle dans un bandeau. Elle est générée, pas écrite à la main : `node design/tools/build-standalone.mjs` relit `maquette/Main.dc.html` et y ajoute un mini-moteur (`tools/runtime.js`). Les polices viennent de Google Fonts : hors ligne, le navigateur en prend d'autres, sans conséquence sur le fonctionnement. Non publiée : GitHub Pages n'est pas activé.

### Version de test pour des tiers (GitHub Pages, non activé)

`node design/tools/build-standalone.mjs --test --out site/index.html` produit la variante de test : bandeau « Version de test, aucune commande réelle », bruit de talons conservé (source et licence : `CREDITS.md`), lien « Donner mon avis » si la variable `FEEDBACK_URL` (adresse https) est définie. Le workflow `.github/workflows/pages.yml` la publie, **à lancer à la main** ; rien ne part tant que Pages n'est pas activé et le workflow lancé. Une page GitHub Pages est publique.

## Sources (`maquette/`)

Fichiers `.dc.html` produits avec Claude Design. Ils ne s'ouvrent pas seuls dans un navigateur : ils ont besoin du moteur de l'éditeur (`support.js`). Ils servent de référence pour l'implémentation React.

| Fichier | Contenu |
|---|---|
| `Main.dc.html` | Scène complète : entrée, vitrine (pile de boîtes kraft sur un guéridon, tapis en carreaux, gros plan pour modifier une boîte, « Annuler », vignette de Sami), chat de Sami, caisse (reçu à gauche, actions à droite) ; comportements décrits dans `SPEC.md` FR-46 |
| `Entree.dc.html`, `Caisse.dc.html` | Même scène, ouverte sur l'entrée ou la caisse |
| `Chef.dc.html` | Écran cuisine : lots à lancer, vitrine triée par priorité, commandes par boîte (livraison ou à emporter), demande prévue |
| `Emballage.dc.html`, `SacCarton.dc.html` | Emballage (ancienne version, à mettre à jour : une boîte par personne) |
| `canvas.json` | Disposition des écrans dans l'éditeur ; le lien s'ouvre sur l'entrée |

## À vérifier avant de rendre le dépôt public

- `Main.dc.html` contient un court extrait de bruits de pas (talons), tiré d'un enregistrement Pixabay (auteur dragon-studio, Pixabay Content License) : attribution non obligatoire mais donnée, redistribution du fichier seul interdite (le fichier brut n'est pas dans le dépôt). Détails dans `CREDITS.md`. Le « toc » joué quand une portion entre dans une boîte est synthétisé dans la page (Web Audio) : aucun fichier son, aucune licence.
