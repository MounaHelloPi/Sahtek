# Point de reprise (mis à jour le 20 décembre 2026)

Fichier à lire en premier pour reprendre le travail. Toutes les données du projet sont **simulées**. Règles non négociables : `CLAUDE.md`. Détail fonctionnel : `SPEC.md`. Si ce fichier et le dépôt divergent, le dépôt a raison : corriger ce fichier.

## État actuel

- **Tranche 1** (squelette commande → stock → alerte écran cuisine, CI, Docker Compose) : fusionnée sur `main` (PR 7).
- **Tranche 2** (moteur « rythme », simulateur avec graine, baseline) : fusionnée sur `main` (PR 8). Rapport : `docs/simulation/rapport.md` (graines 42 à 71).
- Maquettes front validées : fusionnées (PR 3 à 6), dans `design/maquette/` ; la caisse n'existe encore qu'en maquette.
- Modules backend présents (`backend/src/main/java/com/sahtek/`) : `journal`, `orders`, `catalogstock`, `engine`, `kitchen`, `simulator`, `config`. Le module `recommendation` n'existe pas encore (tranche 5).
- Front React + TypeScript (Vite) dans `frontend/` : vitrine (catalogue, onglets, recherche, « + Ajouter » / « Bientôt de retour »). Le plateau n'est encore qu'un compteur par portion ; pas de boîtes, pas de SSE, pas de caisse.

## Décisions prises

- Journal d'événements : table PostgreSQL en ajout seul, JSON versionné (ADR 0002). Pas de Kafka (ADR 0008).
- Outils : Maven, Java 25, Spring Boot 4.2.1 (ADR 0018). Tests avec PostgreSQL embarqué (zonky), sans Docker.
- Moteur : politique « rythme » simple par défaut (`sahtek.engine.policy: rate`), marge 10 min, fenêtre 30 min, plancher de début de service 10 min. La variante « profil horaire + tendance » reste en option (`trend`, marge 5 min). Critère de Mouna : un algorithme simple et stable plutôt qu'un algorithme fin qui peut diverger (ADR 0017). Aucune valeur en dur : tout dans `application.yml`.
- Assistant : à règles avancées, **sans LLM** dans la version livrée (ADR 0013). ADR 0013 à 0016 sont **acceptées**.
- Neutralité entre fournisseurs si un LLM est un jour branché (ADR 0014) : aucun n'est favorisé, Anthropic compris. Spring AI ou adaptateur écrit à la main : question restée ouverte.
- Périmètre : pas de design ni de stock d'emballage, mais la facturation par boîte reste (FR-32, FR-34).
- Design : décor de resto de Sidi Bou Saïd, pas de pixel ni de rétro ; jamais d'incitation (étoiles, combo, récompense). Le client ne voit jamais le stock. Voir SPEC FR-46a à f.
- Vitrine : prix du backend (`application.yml`), pas ceux de la maquette ; grammage et nutrition laissés de côté (décision de Mouna, 20 déc.). Onglet « Les plus vendus » absent tant qu'aucun classement n'est exposé au client.
- Le design est validé par Mouna avant tout envoi au dépôt.

## Ce qui reste ouvert

- **Tranche 3** (SPEC § 10, du 29 déc au 4 jan) : scène illustrée à hotspots (SVG/CSS), vitrine en direct (SSE, ADR 0007), caisse, commande rapide. Critère de fin : FR-1 à FR-5.
- **Son « Cash Register Purchase »** : à déposer par Mouna (Pixabay, freesound_community, 2 s, https://pixabay.com/sound-effects/film-special-effects-cash-register-purchase-87313/). Le téléchargement depuis le conteneur cloud est bloqué ; à faire en local. Ajouter source et licence dans `design/CREDITS.md` (comme pour le bruit de talons : ne pas ajouter le fichier brut de façon redistribuable).
- Tranches suivantes : 4 mode manuel, 5 assistant optionnel, 7 déploiement (6 = 3D, bonus après le 15 janvier).
- Réserves du simulateur : profils horaires à tirer de vraies données ; limite de lots simultanés (grill) non simulée ; gaspillage et temps d'attente non mesurés ; demande simulée en escalier au début du rush.

## Commandes

```
cd backend && mvn -B verify                    # build + tests (PostgreSQL embarqué)
docker compose up --build                      # puis http://localhost:8080/kitchen.html
cd frontend && npm ci && npx vite              # vitrine sur http://localhost:5173 (/api vers le backend)
cd frontend && npm test                        # tests du front (Vitest)
cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30 --out=target/simulator"   # simulateur
```

Le rapport du simulateur est commité dans `docs/simulation/`. La CI est dans `.github/workflows/ci.yml`.

## Prochaine étape recommandée

1. Mouna dépose le son de la caisse (source et licence dans `design/CREDITS.md`).
2. Tranche 3, suite : boîtes et tapis (FR-31, FR-46), vitrine en direct (SSE), puis caisse. Reprendre le design de `design/maquette/`, hotspots accessibles au clavier, cibles ≥ 44 px.
3. Échéances : vitrine en direct au 4 janvier, gel des fonctionnalités le 11 janvier, livraison le 15 janvier 2027.
4. Au moindre doute sur un seuil métier, un prix ou le contenu d'une ADR : demander à Mouna.
