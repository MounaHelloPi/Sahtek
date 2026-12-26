<div align="center">

# Sahtek

**Ici, tu paies ce que tu manges.**

Resto healthy en ligne : le client compose son repas portion par portion, prix affichés, et commande pour le bureau. Une **deuxième boutique** propose des repas préparés **prêts à cuire** (crus ou précuits, à finir chez soi).

**Démo en ligne : <https://sahtek-byv.pages.dev>** (données simulées, aucune commande réelle ; le serveur gratuit s'endort, la première requête peut prendre 1 à 2 minutes).
Côté backoffice, une équipe suit les **commandes** (reçue, en préparation, prête, remise) et gère un **catalogue à variantes** comme en grande surface. Les produits et leur disponibilité se règlent à la main ; Sami, l'assistant du client, est à règles et **optionnel**.

![Données simulées](https://img.shields.io/badge/donn%C3%A9es-simul%C3%A9es-F6F1E6?style=flat-square&labelColor=12294D)
![Livraison](https://img.shields.io/badge/livraison-15%20janvier%202027-1F4E9C?style=flat-square)
![Statut](https://img.shields.io/badge/statut-d%C3%A9mo%20en%20ligne-86A05B?style=flat-square)
![Java](https://img.shields.io/badge/Java-Spring%20Boot-12294D?style=flat-square)
![React](https://img.shields.io/badge/React-TypeScript-1F4E9C?style=flat-square)

<img src="design/captures/1-entree.png" alt="Maquette : l'entrée du resto, porte bleue et ardoise « Ici, tu paies ce que tu manges »" width="720">

<sub>Projet portfolio : stock, ventes, valeurs nutritionnelles, prix et délais sont tous simulés.</sub>

[Démo](#démo-en-ligne) · [Parcours client](#le-parcours-client) · [Repas prêts à cuire](#la-deuxième-boutique--repas-prêts-à-cuire) · [Côté backoffice](#côté-backoffice) · [Simulation de Sami](#simulation-de-sami) · [Sami](#sami-lassistant-du-client-optionnel) · [Lancer](#lancer-le-projet) · [Stack](#stack) · [Maquettes](#maquettes) · [Documents](#documents)

</div>

---

## Démo en ligne

- Site : <https://sahtek-byv.pages.dev> (front sur Cloudflare Pages, serveur sur Render, base sur Neon, offres gratuites ; mise en ligne automatique à chaque fusion sur `main` une fois la CI verte).
- **Données simulées** : stock, prix, délais, commandes. Le paiement est simulé, le numéro de téléphone du resto est fictif.
- Le serveur gratuit s'endort après un moment sans visite : ouvrir la page 2 minutes avant une démonstration.
- Les comptes du backoffice ne sont pas publics ; l'écran cuisine se montre en local (voir « Lancer le projet »).

## Le parcours client

| | Étape | Ce qui se passe |
|:-:|---|---|
| 1 | **Entrée** | Panorama de la journée : un chemin au bord de la mer où le client choisit où aller (goûters, portions cuites, prêt à cuisiner), la lumière passant du matin au soir. |
| 2 | **Vitrine** | Portions présentées comme en pâtisserie, recherche, quantités en grammes ou en pièces, protéines et IG indicatifs. |
| 3 | **Tapis roulant** | Les portions vont dans des boîtes (une par personne, nommables), glisser-déposer possible. |
| 4 | **Sami** *(optionnel)* | Commande en texte libre, en français avec un peu de darija (« zouz merguez »). Il propose, le client confirme. |
| 5 | **Caisse** | Livraison ou à emporter, sous-total par boîte (emballage et part de livraison compris), paiement simulé. |

## La deuxième boutique : repas prêts à cuire

Depuis le lieu « Prêt à cuisiner » du panorama, le client entre dans un **rayon frais ouvert**, comme au supermarché, et remplit un **chariot** (la boîte reste réservée aux portions cuites).

- **25 plats** répartis en rayons, un rayon par écran : poulet, viandes, brik danouni et farces, végétarien, soupes. Chaque plat indique sa conservation (frais ou surgelé), sa durée et sa cuisson. Merguez, kefta et farces à base de viande hachée sont **surgelées**.
- **Caisse unique** pour les boîtes et le chariot : la livraison est comptée une seule fois, le téléphone est demandé en livraison, la position se donne sur une carte ou à la main. À la caisse, Sami peut suggérer un complément.
- **Même règle que la vitrine** : le client ne voit jamais le stock, seulement « + Ajouter » ou « Bientôt de retour ».
- **Côté cuisine** : les commandes avec chariot s'affichent en deux blocs (boîtes, chariot) ; une commande de chariot seul n'a pas de boîte.
- Plats, prix, durées et conservation sont **simulés** et réglés dans la configuration (`sahtek.ready-meals`).
- **Pas encore livré** : la mise en page mobile du rayon frais est en cours de validation par Mouna ; le « chariot unique côté cuit » est codé mais pas fusionné ; pas de rayon poissons ni de glisser-déposer dans le frigo ; pas de réglage des plats en backoffice.

> **Le client ne voit jamais le stock.** Seulement « + Ajouter » ou « Bientôt de retour ». Seul le chef voit les chiffres.

## Côté backoffice

- **Commandes** : une seule liste pour les trois boutiques (portions cuites, prêt à cuisiner, goûters healthy), avec le contenu exact (boîtes, chariot, variantes), le téléphone masqué et quatre étapes : reçue, en préparation, prête, remise. Une action principale par carte, raison jamais obligatoire.
- **Catalogue** : rayon › famille › produit › variante (référence, format, prix, prix au kilo, allergènes, état en vente / sur commande / masquée), recherche, modification groupée, duplication. Chaque enregistrement est un événement du journal en ajout seul, visible côté client sans redéploiement ; retirer un produit ne l'efface pas.
- **Rôles et paramétrage à chaud** : cuisine, opérateur, admin ; plafonds de la caisse, seuils de Sami, tout journalisé.
- Menu latéral, style « Clair », cibles tactiles d'au moins 44 px, états toujours doublés d'un libellé, bandeau « Données simulées ».
- La disponibilité côté client ne vient plus d'un stock de lots : elle se règle dans le catalogue. Le client ne voit jamais de stock.

> **Historique.** Jusqu'au 26 décembre 2026, une cuisine « le passe » (lots, mode manuel, moteur « rythme », assistant à règles) et son simulateur de lots existaient. Ils ont été retirés quand le backoffice a été recentré sur les commandes et les variantes ; le commit `1d8abcf` de `main` les contient encore. Leurs chiffres ne sont plus reproductibles sur la version actuelle et ne sont donc plus publiés.

## Simulation de Sami

> **Données simulées.** Clients, mots et fournisseur de langage sont fictifs.

Le simulateur de Sami (graines 42 à 71, 600 phrases par simulation, faux fournisseur dont l'exactitude est un réglage) mesure la mécanique d'apprentissage, pas un vrai modèle : voir [`docs/simulation/rapport-sami.md`](docs/simulation/rapport-sami.md).

## Sami, l'assistant du client (optionnel)

- **Sami** (chat du client) lit le français et un peu de darija avec un parseur à règles, apprend de nouveaux mots avec confirmation du client puis relecture de l'admin (ADR 0019), et dispose d'un repli LLM **branché seulement à un faux fournisseur** dans les tests et le simulateur. Aucun vrai fournisseur n'est branché ; le choix se ferait sur critères de succès, sans favori (ADR 0014).
- Le but technique du backend est la **sobriété en tokens** (ADR 0015, 0023) : le déterministe d'abord, un LLM seulement quand les règles ne suffisent pas, mesuré au simulateur.
- Coupe-circuit et plafond quotidien d'appels : plafond codé (`CappedProviderClient`) ; coupe-circuit Resilience4j seulement si un fournisseur externe est branché un jour.

## Lancer le projet

```
docker compose up -d db                          # la base
cd backend && mvn -B verify                      # build + tests (PostgreSQL embarqué)
cd frontend && npm test                          # tests du front
cd backend && mvn -q compile exec:java@sami -Dexec.args="--seed=42 --runs=30 --out=target/simulator"   # simulation de Sami
```

Backoffice : `http://localhost:8080/kitchen.html` (comptes de démo simulés). Détails dans [`docs/REPRISE.md`](docs/REPRISE.md).

## Ce qui n'est pas en ligne

La démo gratuite est en ligne depuis le 24 décembre 2026 (procédure : [`docs/deploiement-gratuit.md`](docs/deploiement-gratuit.md)). Elle reste **simulée** : pas de paiement réel, pas d'intégration de livraison, pas de caisse physique. Restent avant la livraison : profil `production` (pas de comptes de démo), vrai numéro de téléphone, code admin choisi par Mouna.

## Stack

| Couche | Choix |
|---|---|
| Backend | Java 25, Spring Boot 4.2 (monolithe modulaire : `journal`, `orders`, `catalogstock`, `kitchen` (commandes), `recommendation` (Sami), `learning`, `access`, `settings`, `simulator`), PostgreSQL, journal d'événements en ajout seul |
| Front | React + TypeScript, SSE pour le temps réel |
| Infra | Docker Compose, GitHub Actions ; démo en ligne gratuite sans carte (Cloudflare Pages, Render, Neon), voir `docs/deploiement-gratuit.md` |

## Maquettes

| Entrée | Vitrine | Caisse |
|:-:|:-:|:-:|
| <img src="design/captures/1-entree.png" alt="Entrée"> | <img src="design/captures/2-vitrine.png" alt="Vitrine"> | <img src="design/captures/3-caisse.png" alt="Caisse"> |

Palette tirée des maquettes : bleu porte `#1F4E9C`, marine `#12294D`, crème `#F6F1E6`, vert olive `#86A05B`. Polices : Outfit (titres) et DM Sans (texte).

Sources et détails dans [`design/`](design/README.md).

## Documents

| Document | Contenu |
|---|---|
| [`SPEC.md`](SPEC.md) | Exigences fonctionnelles et non fonctionnelles, plan par tranches |
| [`CLAUDE.md`](CLAUDE.md) | Règles de travail et d'architecture du projet |
| [`docs/adr/`](docs/adr/README.md) | Décisions d'architecture |
| [`design/`](design/README.md) | Maquettes interactives et captures |
| [`docs/RAPPORT-FINAL.md`](docs/RAPPORT-FINAL.md) | Rapport final : ce qui est fait, mesuré, limité |
| [`docs/VIDEO.md`](docs/VIDEO.md) | Scénario court de la vidéo de démonstration |
| [`docs/simulation/`](docs/simulation/rapport-sami.md) | Rapport de la simulation de Sami (graines et configuration) |
| [`docs/stack-java-spring.md`](docs/stack-java-spring.md) | Fonctions Java et Spring retenues, avec leur justification |

## Statut

Au 25 décembre 2026 : démo en ligne sur <https://sahtek-byv.pages.dev>, avec la deuxième boutique (repas prêts à cuire, chariot, caisse unique). Backend, front client (scène, vitrine en direct, boîtes, caisse simulée, mobile), cuisine « le passe » avec mode manuel, assistant à règles, Sami et son backoffice sont codés sur `main`. Reste : mise en page mobile du rayon frais à valider, validations à l'écran par Mouna, valeurs des portions cuites, vidéo. Liste ordonnée : [`docs/PRIORITES.md`](docs/PRIORITES.md). Gel des fonctionnalités le 11 janvier, livraison visée le **15 janvier 2027**.
