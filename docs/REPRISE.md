# Point de reprise (mis à jour le 23 décembre 2026)

Fichier à lire en premier pour reprendre le travail. Toutes les données du projet sont **simulées**. Règles non négociables : `CLAUDE.md`. Détail fonctionnel : `SPEC.md`. Si ce fichier et le dépôt divergent, le dépôt a raison : corriger ce fichier.

## État actuel

- **Tranche 1** (squelette commande → stock → alerte écran cuisine, CI, Docker Compose) : fusionnée sur `main` (PR 7).
- **Tranche 2** (moteur « rythme », simulateur avec graine, baseline) : fusionnée sur `main` (PR 8). Rapport : `docs/simulation/rapport.md` (graines 42 à 71).
- Maquettes front validées : fusionnées (PR 3 à 6), dans `design/maquette/`.
- Modules backend présents (`backend/src/main/java/com/sahtek/`) : `journal`, `orders`, `catalogstock`, `engine`, `kitchen`, `simulator`, `config`. Le module `recommendation` contient le parseur de Sami ; le `Recommender` du moteur (tranche 5) existe depuis le 23 déc. : `Recommender`, `RulesRecommender` (règles du moteur, défaut et repli), `AssistantRecommender` (assistant à règles, **désactivé par défaut** : `sahtek.recommendation.assistant.enabled`, utilisé alors en mode « Assistant » ; sinon « rythme » propose), `engine/LaunchGuard` (le moteur valide), beans dans `config/RecommenderConfig`. L'explication est exposée par `GET /api/kitchen/alerts` (`explanation`) mais pas encore affichée. Ajoutés depuis : `access`, `settings`, `learning`.
- **Front React + TypeScript (Vite)** dans `frontend/` : fusionné sur `main` (PR 12, 13, 14, 16, 17 ; PR 15 pour la scène d'entrée). Les branches `tranche3-catalogue`, `tranche3-boites` et `tranche3-caisse` sont fusionnées et n'ont plus de PR ouverte.
  - Vitrine : catalogue, onglets, recherche, « + Ajouter » / « Bientôt de retour ». Vitrine en direct (SSE, FR-3) : `GET /api/catalog/stream` pousse la disponibilité (booléens seulement), le front s'y abonne.
  - Plateau : pile, tapis, boîtes, gros plan et « Annuler » (FR-46a, b, d, e), glisser-déposer, vol des portions et « toc » (FR-36, FR-46c), vérifiés par Mouna dans le navigateur.
  - Caisse : reçu par boîte avec emballage et part de livraison, sous-total par boîte, retrait livraison / à emporter, adresse obligatoire en livraison, paiement simulé, confirmation « qui paie quoi », « Nouvelle commande ». Tapis qui part vers la caisse, total de la vitrine complet (FR-29, FR-32, FR-34, FR-36, FR-41, FR-42).
  - Heure limite (FR-5) : le serveur refuse après l'heure, le front l'affiche et bloque « Payer ».
  - Entrée « Le petit village » (`Village.tsx`, FR-38) : maison bleue = vitrine des portions cuites, maison verte = « Bientôt » (vitrine repas préparés non validée, pas codée) ; avancée vers la maison bleue 1,9 s puis fondu. `App` démarre sur l'entrée (`start="vitrine"` dans les tests).
  - Fournisseur de langage (ADR 0014, 0015), codé mais **désactivé** (`sahtek.recommendation.provider.kind: NONE`) : interface `ProviderClient`, adaptateurs `AnthropicProviderClient` (Messages API, clé dans `ANTHROPIC_API_KEY`) et `OllamaProviderClient` (`/api/chat`, local), enveloppe `CappedProviderClient` (budget d'entrée et plafond quotidien). Budgets 800 / 200 tokens et plafond 100 appels/jour : hypothèses. Pas encore branché à Sami ; coupe-circuit Resilience4j absent (CLAUDE.md le demande dès qu'un fournisseur externe est actif ; dépendance à ajouter, à valider).
  - Sami (chat, FR-35, FR-37, FR-40), codé : parseur pur `recommendation/SamiParser` (alias, quantités, boîtes, modifications, plafonds de `sahtek.recommendation.sami`), endpoint `POST /api/assistant/parse` (`orders/SamiController`, sans écriture), panneau `frontend/src/components/SamiChat.tsx`, application après confirmation (`frontend/src/sami.ts`). Règles et gabarits : `docs/sami-regles-proposition.md`. Fermeture du chat au changement de zone (FR-37) et vignette grisée si Sami est indisponible (FR-46f) faites. Pas encore : passage de la vitrine à 5 colonnes (mise en page à valider).

## Sami : auto-apprentissage (22 déc., ADR 0019, FR-51 à FR-53)

Tranches 1 à 3 de `docs/sami-auto-apprentissage.md` codées (voir son § 11, avec les écarts). Questions de confirmation dans le chat, votes anonymes (session hachée), candidates → « prête à relire » → relecture Admin (onglet « Sami : mots appris »), lexique appris lu par le parseur, rétention 30 jours, limite de messages par visiteur (10/min, 100/jour), mention « Simulation » dans le chat. Package `learning` (persistance) à côté de `recommendation` (calcul pur). **Étape 4 faite (23 déc., FR-54)** : repli LLM `SamiLlmFallback` (dans `recommendation`, seul à appeler `ProviderClient`), faux fournisseur `kind: FAKE`, cache exact, plafond par session, événements `SAMI_PHRASE_INTERPRETED` et `SAMI_LLM_CALLED`, simulateur de Sami : `cd backend && mvn -q compile exec:java@sami -Dexec.args="--seed=42 --runs=30 --out=../docs/simulation"`, rapport dans `docs/simulation/rapport-sami.md` (hypothèses : clients, fautes et fournisseur fictifs). Aucun vrai fournisseur n'est branché ; le choix reste à faire sur critères de succès (ADR 0014). Tous les seuils sont des hypothèses. **Profil « test proches »** (`SPRING_PROFILES_ACTIVE=proches`, `application-proches.yml`) : un seul compte admin dont le code vient de `SAHTEK_ADMIN_PIN` (sans valeur par défaut, le démarrage échoue sans lui), seuils de promotion bas (2 clients, 1 h), limites de messages et de votes plus serrées ; relecture admin toujours obligatoire. Il manque encore un hébergement (tranche 7), HTTPS et un vrai numéro de téléphone.

## Backoffice : rôles et paramétrage (22 déc., ADR 0021, FR-48 à FR-50)

Écran `kitchen.html` + `theme.css` (backoffice moderne, style « Clair » validé le 24 déc. : navigation latérale, boutique choisie dans la barre latérale, indicateurs du jour, bordures fines ; l'urgence = barre latérale colorée + symbole + libellé ; tiroir sur téléphone) + `focus.js` (mode Focus : une action à la fois, bascule « Vue complète », point d'extension `window.kcFocusTasks`) + `cuisine.js` (cuisine « le passe », FR-20, ADR 0024) + `backoffice.js` : connexion (prénom + code), onglets Cuisine / Commandes / Paramétrage / Journal / Comptes selon le rôle. Modules `access` (comptes, session, `@RequiresRole`) et `settings` (réglages à chaud, journal `SETTING_CHANGED`). Comptes de démo SIMULÉS : Karim (cuisine, 1111), Salma (opérateur, 2222), Mouna (admin, 3333), codes surchargeables par `SAHTEK_DEMO_PIN_*` ; en production, profil `production` : un seul compte admin (`SAHTEK_ADMIN_PIN`), pas de comptes de démo (ADR 0022). Carte (onglet « Carte », `carte.js`, `CarteService`, événement `CARTE_SAVED` : catégories, ordre, masquer, retirer sans effacer, nouveaux plats prêts à cuire ; `/api/catalog` et `/api/ready-meals` suivent la Carte ; ajout d'une portion cuite non géré). Relecture de Sami : onglet Admin « Sami : mots appris » (fait). Réglages par portion : Paramétrage > Portions (`portions.js`, FR-55, ADR 0025 : `EffectiveCatalog` rejoue `PORTION_SETTING_CHANGED`, `STOCK_ADJUSTED`, `PORTION_VALIDATED` par-dessus le fichier ; le simulateur lit le fichier seul).

- **Version mobile et web validées (21 déc., PR en attente de validation à l'écran)** : sous 600 px, en-tête fixe + carte défilante par zone + onglets du bas + plateau du bas (variante A) + feuilles (plateau, Sami, gros plan) ; boîtes à plat identiques sur le bureau et sur mobile (SPEC FR-46b, FR-46g) ; numéro de téléphone fictif `+216 71 000 000` dans l'en-tête (FR-47), réglé par `VITE_RESTAURANT_PHONE` ou `frontend/src/config.ts`, **à remplacer avant mise en ligne**. Code : `useMobile`, `MobileDock`, `TraySheet`, `ZoneTabs`, `EntreePortrait`, `PhoneLink`. Les 9 corrections de la relecture UI (`/mnt/project-files/ux-mobile/relecture-non-appliquee.md`) ne sont PAS appliquées : Mouna les valide une par une. Pas encore en mobile : sections repliables de la caisse (la caisse reste une seule colonne qui défile).

## Décisions prises

- Journal d'événements : table PostgreSQL en ajout seul, JSON versionné (ADR 0002). Pas de Kafka (ADR 0008).
- Outils : Maven, Java 25, Spring Boot 4.2.1 (ADR 0018). Tests avec PostgreSQL embarqué (zonky), sans Docker.
- Moteur : politique « rythme » simple par défaut (`sahtek.engine.policy: rate`), marge 10 min, fenêtre 30 min, plancher de début de service 10 min. La variante « profil horaire + tendance » reste en option (`trend`, marge 5 min). Critère de Mouna : un algorithme simple et stable plutôt qu'un algorithme fin qui peut diverger (ADR 0017). Aucune valeur en dur : tout dans `application.yml`.
- Assistant : à règles avancées, **sans LLM** dans la version livrée (ADR 0013). ADR 0013 à 0016 sont **acceptées**.
- Neutralité entre fournisseurs si un LLM est un jour branché (ADR 0014) : aucun n'est favorisé, Anthropic compris. Spring AI ou adaptateur écrit à la main : question restée ouverte.
- Périmètre : pas de design ni de stock d'emballage, mais la facturation par boîte reste (FR-32, FR-34).
- Design : décor de resto de Sidi Bou Saïd, pas de pixel ni de rétro ; jamais d'incitation (étoiles, combo, récompense). Le client ne voit jamais le stock. Voir SPEC FR-46a à f.
- Vitrine : prix du backend (`application.yml`), pas ceux de la maquette ; grammage, protéines et IG affichés comme dans la maquette (décision de Mouna, 20 déc. ; FR-25 à FR-27). Valeurs dans `sahtek.catalog` (`unit`, `quantity`, `protein-grams`, `glycemic-index`), à valider par un nutritionniste. Les 34 portions de la maquette sont dans `sahtek.catalog` (prix de la maquette ; escalope 4,500, méchouia 2,500, boulgour IG 48). Pour les 31 nouvelles, stock, seuils, lots, délais et profil horaire sont des valeurs par défaut SIMULÉES (à remplacer) ; leur popularité au simulateur est à 0, donc le simulateur ne tire que les 3 portions d'origine (escalope, boulgour, mechouia). Onglet « Les plus vendus » (FR-30, accueil) : classement = ventes du journal (`BestSellers`), `sahtek.storefront.best-seller-count: 12`, seul le rang part au client (`bestSellerRank` dans `/api/catalog`). Une portion sans vente n'a pas de rang ; tant qu'aucune commande n'existe, l'onglet est absent. Le classement se met à jour au rechargement de la page (pas dans le flux SSE).
- Tarifs de la caisse dans `application.yml` (`sahtek.checkout` : emballage 0,60 DT par boîte remplie, livraison 4,00 DT, délais 30 min livraison / 12 min à emporter) : valeurs d'EXEMPLE de la SPEC, à confirmer par Mouna. Le front les lit via `GET /api/checkout/settings`, jamais en dur. Le serveur recalcule le prix en millimes (`Pricing`) et fait foi ; le front n'affiche qu'un aperçu identique. Livraison par défaut, à emporter sans adresse ; `POST /api/orders` accepte des boîtes nommées, la forme `items` seule reste valable.
- Heure limite (FR-5, choix de Mouna, 20 déc.) : délai glissant, pas de créneaux fixes. `sahtek.checkout.order-cutoff: "13:30"` (valeur d'EXEMPLE : fin de service 14 h moins 30 min) et `time-zone: Africa/Tunis`. Le serveur refuse après l'heure (409, sans toucher au stock) et `GET /api/checkout/settings` donne `orderCutoff` et `ordersOpen` ; le front affiche l'heure limite et bloque « Payer ». En dev, après 13 h 30 à Tunis, toute commande est refusée : normal. Même heure pour livraison et à emporter. Les tests qui commandent fixent l'horloge à 12 h 30.
- Lancement en dev : la base dans Docker, le backend et le front depuis IntelliJ (choix de Mouna, 20 déc.).
- Flux SSE (ADR 0007) : chaque connexion reçoit l'état complet puis chaque changement, ce qui règle la reprise après coupure (EventSource se reconnecte seul). Le journal publie `JournalAppended` ; `PublicAvailability` recalcule après validation de la transaction et ne pousse que si l'état change. Délai et battement dans `sahtek.stream`. Bandeau d'activité (FR-1d), décision de Mouna (20 déc.) : un produit hors stock ne s'affiche pas. Le bandeau n'annonce que les lots prêts (une portion qui revient en vitrine, dérivée des transitions du flux, `frontend/src/activity.ts`) ; ni « épuisée » ni « stock bas » (règle 8). Le « plus que N » de la maquette n'est pas repris.
- Le design est validé par Mouna avant tout envoi au dépôt.

## Ce qui reste ouvert

Voir **`docs/PRIORITES.md`** : liste unique et ordonnée (à faire par Mouna, à coder dans l'ordre, petits écarts, après le 15 janvier). Elle remplace les anciennes sections « Ce qui reste ouvert » et « Prochaine étape recommandée » de ce fichier.

Rappels qui restent utiles ici : le son « Cash Register Purchase » est branché mais le fichier `frontend/public/sounds/cash-register.mp3` manque (sans lui, la commande se passe sans son ; source et licence dans `design/CREDITS.md`). Les 31 portions ajoutées à la maquette ont des valeurs opérationnelles par défaut SIMULÉES (stock 20, seuil 5, lot 10, délai 8 min, capacité 5, max 30, min 3, profil plat), à valider ; le rapport `docs/simulation/` n'a pas été regénéré depuis. Le simulateur ne tire que les 3 portions d'origine.

## Commandes

Lancement en dev (base dans Docker, backend et front depuis IntelliJ) :

1. `docker compose up -d db` : la base seule. Ne pas lancer `docker compose up` sans `db` : le conteneur `backend` prendrait le port 8080 en même temps que l'IDE.
2. Backend : configuration Spring Boot `SahtekApplication` dans IntelliJ, sur http://localhost:8080 (écran cuisine : `/kitchen.html`).
3. Front : script `dev` de `frontend/package.json` (flèche verte dans l'IDE), sur http://localhost:5173 ; `/api` part vers le backend sur 8080.

Pour savoir qui occupe un port sous Windows : `Get-NetTCPConnection -LocalPort 8080` (PowerShell).

Sur le PC de Mouna, la stratégie de contrôle d'application de Windows bloque les binaires natifs de PostgreSQL embarqué (`pg_ctl.exe`) et d'oxlint : les tests backend qui ont besoin de la base et le lint du front ne tournent qu'en CI. Maven n'est pas dans le PATH : celui d'IntelliJ est dans `IntelliJ IDEA 2026.3.2\plugins\maven-plugin\lib\maven3\bin\mvn.cmd` (avec `JAVA_HOME` sur le JDK 25 de `~/.jdks`).

```
cd backend && mvn -B verify                    # build + tests (PostgreSQL embarqué)
docker compose up --build                      # tout dans Docker, sans IDE : http://localhost:8080/kitchen.html
cd frontend && npm test                        # tests du front (Vitest)
cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30 --out=target/simulator"   # simulateur
```

Le rapport du simulateur est commité dans `docs/simulation/`. La CI est dans `.github/workflows/ci.yml`.

## Prochaine étape

Voir `docs/PRIORITES.md`. Échéances : gel des fonctionnalités le 11 janvier, livraison le 15 janvier 2027. Au moindre doute sur un seuil métier, un prix ou le contenu d'une ADR : demander à Mouna.
