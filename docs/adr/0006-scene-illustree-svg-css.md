# ADR 0006 — Scène illustrée à hotspots (SVG/CSS) plutôt que 3D

**Statut :** Acceptée

## Contexte
L'interface veut être immersive, mais la livraison est fixée au 15 janvier 2027 et la 3D est risquée en temps et sur mobile (NFR-3). Les illustrations sont le principal poste de temps du front (SPEC § 11).

## Décision
Scène panoramique illustrée avec des hotspots en SVG/CSS (FR-1), caméra par translation CSS, avec repli « Commande rapide » (FR-4). La 3D (React Three Fiber) est un bonus après la livraison et ne doit jamais bloquer le reste. Hotspots accessibles au clavier, avec libellé.

## Conséquences
- Rendu fluide sur mobile courant, sans dépendance 3D.
- Visuels originaux ou sous licence libre ; le son de talons (FR-38) vient de Pixabay (auteur dragon-studio, Pixabay Content License, pas CC0) : attribution non obligatoire mais donnée, redistribution du fichier seul interdite, donc seul un extrait de 4 pas est intégré à la maquette et le fichier brut n'est pas dans le dépôt ; voir `design/CREDITS.md`. Texte légal complet à relire avant tout usage commercial.
- Animations et son coupés si le système demande de réduire les animations.

## Questions ouvertes
- Aucune sur la décision ; la tranche 6 (3D) n'a pas de date.
