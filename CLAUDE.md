# CLAUDE.md — resto-healthy

Projet portfolio : commande en ligne d'un resto healthy « paie ce que tu manges », avec un backoffice centré sur les commandes et un catalogue à variantes, et Sami, un assistant à règles **optionnel**. Le moteur de pilotage du rush, « Lancer un lot » et le simulateur de lots ont été retirés le 26 déc. 2026 (point de retour : commit `1d8abcf`). Toutes les données sont **simulées**. Voir `SPEC.md` pour le détail fonctionnel. **Pour reprendre le travail, lis d'abord `docs/REPRISE.md`** (état, décisions) puis `docs/PRIORITES.md` (liste unique et ordonnée de ce qui reste). Échéance de livraison : 15 janvier 2027.

## Règles non négociables

1. **Le cœur fonctionne sans LLM.** Aucun module hors `recommendation` n'importe le client LLM.
2. **Sami propose, le client dispose.** Sami ne fait que proposer des portions ; rien n'est ajouté sans confirmation du client, et le serveur valide chaque commande. (Ancienne règle « l'agent propose, le moteur dispose » : sans objet depuis le retrait du moteur.)
3. **Horloge injectable.** Jamais de `Instant.now()` / `LocalDateTime.now()` direct : toujours `java.time.Clock` injectée. Sans cela, tests et simulateur sont faux.
4. **Seuils métier = configuration**, jamais en dur (durée max en vitrine, délai de production, marge, capacité des lots).
5. **Pas de chiffre inventé.** Les métriques viennent de la simulation de Sami, avec la graine et la config qui les ont produites.
6. **Le README et les rapports disent que les données sont simulées.**
7. **Le backoffice est un produit à part entière.** L'écran cuisine reçoit le même soin de design que le front client : cibles tactiles ≥ 44 px, une action principale par carte, textes lisibles, pas de clignotement, états doublés d'un libellé (jamais la couleur seule), repli complet sans assistant. Critères détaillés dans `SPEC.md` § 6b.
8. **Le client ne voit jamais le stock** (ni quantités, ni « plus que N »). Il voit seulement « + Ajouter » ou « Bientôt de retour ». Seul le chef voit les chiffres.
9. **Déterministe d'abord, tokens au minimum.** Le code déterministe est la voie par défaut ; un LLM (et son raisonnement approfondi) n'est appelé que si c'est pertinent selon le critère de l'ADR 0015. L'optimisation des coûts en tokens est le but technique du backend ; elle se mesure sur le simulateur.

## Stack

- Backend : Java, Spring Boot, monolithe modulaire (modules : `orders`, `catalogstock`, `kitchen` (commandes), `recommendation` (Sami), `learning`, `access`, `settings`, `journal`, `simulator` (simulation de Sami)), PostgreSQL.
- Front : React + TypeScript, scène illustrée à hotspots en SVG/CSS (React Three Fiber en bonus après livraison), SSE pour le stock en direct.
- Infra : Docker Compose en local, GitHub Actions, déploiement gratuit sans carte bancaire en dernière tranche (Cloudflare Pages + Render + Neon, ADR 0022 ; AWS écarté).
- Pas de Kafka au départ ; événements derrière une interface pour pouvoir l'ajouter plus tard.

## Architecture (dépendances autorisées)

- `recommendation` expose l'interface `Recommender` ; implémentations `RulesRecommender` (défaut) et `AgentRecommender`.
- Version livrée : `AgentRecommender` est à règles avancées, sans LLM (ADR 0013). Si un fournisseur externe (LLM) est branché plus tard, il passe par l'interface de fournisseur (ADR 0014) et `AgentRecommender` est alors enveloppé d'un coupe-circuit (Resilience4j) et d'un plafond quotidien d'appels ; en cas d'échec ou de quota, bascule vers `RulesRecommender` et mode formulaires. Ces deux mécanismes ne sont pas implémentés sans fournisseur externe.
- Les événements (commande, lot lancé, portion retirée) sont ajoutés à un journal en ajout seul ; stock et métriques se reconstruisent depuis ce journal.

## Conventions

- Un module = un package racine ; pas d'accès direct aux tables d'un autre module.
- Tests : tout calcul du moteur a des tests unitaires ; le simulateur sert de test d'intégration.
- Commits petits, un par changement logique ; messages à l'impératif.
- Décisions structurantes : un ADR court (contexte, décision, conséquences) dans `docs/adr/`. Pas d'ADR pour les détails.

## Méthode de travail

- Tranches verticales de bout en bout (liste dans `SPEC.md`), squelette fonctionnel d'abord.
- Une tranche est finie quand son scénario de simulateur passe et que les tests sont verts.
- Scène illustrée à hotspots (SVG/CSS) d'abord ; la 3D est un bonus après le 15 janvier 2027 et ne doit jamais bloquer le reste. Hotspots accessibles au clavier, avec libellé.
- Règle de coupe : sans chiffres du simulateur au 28 décembre, rien d'autre ne commence ; gel des fonctionnalités le 11 janvier. Exception décidée par Mouna le 21 décembre 2026 : l'auto-apprentissage de Sami (ADR 0019) est prioritaire et peut démarrer avant ces chiffres ; le gel du 11 janvier reste en vigueur.

## Commandes

Backend (dossier `backend/`, Java 25, Spring Boot 4.2, Maven) :
- Build et tests : `cd backend && mvn -B verify` (PostgreSQL embarqué, pas besoin de Docker).
- Lancement local : `docker compose up --build`, puis écran cuisine sur `http://localhost:8080/kitchen.html`.
- Simulation de Sami (graine et runs en options) : `cd backend && mvn -q compile exec:java@sami -Dexec.args="--seed=42 --runs=30 --out=target/simulator"` ; rapport commité dans `docs/simulation/`.

## Hors périmètre

Intégrations réelles avec les apps de livraison, gestion d'emballage (design et stock ; seule la facturation par boîte est incluse, voir `SPEC.md` § 2) et de commission, caisse physique, paiement réel.

## Quand tu as un doute

Demande plutôt que de supposer, surtout pour : seuils métier, modèle de prix, contenu d'un ADR. Signale toute contradiction avec `SPEC.md` au lieu de la contourner.
