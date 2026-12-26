<div align="center">

# Sahtek

**Ici, tu paies ce que tu manges.**

Commande en ligne d'un resto healthy en Tunisie : des goûters, des portions cuites à composer, et des plats prêts à cuire, avec un seul chariot et une seule caisse.

**Démo en ligne : <https://sahtek-byv.pages.dev>**

![Données simulées](https://img.shields.io/badge/donn%C3%A9es-simul%C3%A9es-F6F1E6?style=flat-square&labelColor=12294D)
![Statut](https://img.shields.io/badge/statut-d%C3%A9mo%20en%20ligne-86A05B?style=flat-square)
![Java](https://img.shields.io/badge/Java-Spring%20Boot-12294D?style=flat-square)
![React](https://img.shields.io/badge/React-TypeScript-1F4E9C?style=flat-square)

<img src="docs/captures/entree.png" alt="L'entrée : un chemin au bord de la mer avec un panneau vers Goûters healthy, Portions cuites et Prêt à cuisiner" width="760">

<sub>Projet portfolio. Stock, prix, délais, commandes et paiement sont **simulés** ; le numéro de téléphone est fictif. Le serveur gratuit s'endort : la première requête peut prendre 1 à 2 minutes.</sub>

</div>

---

## Le site

L'entrée est un panorama qui va du matin au soir : le client suit le chemin et choisit où aller.

| Goûters healthy | Portions cuites | Prêt à cuisiner |
|:-:|:-:|:-:|
| <img src="docs/captures/gouters-healthy.png" alt="Open buffet de goûters peu sucrés" width="300"> | <img src="docs/captures/portions-cuites.png" alt="Vitrine de portions cuites" width="300"> | <img src="docs/captures/pret-a-cuisiner.png" alt="Rayon frais de plats prêts à cuire" width="300"> |
| Petit déj, goûter en famille, garderie : un buffet où l'on touche un plat pour se servir. | Portions présentées comme en pâtisserie, que le client range dans des boîtes (une par personne). | Sachets crus ou à réchauffer, un rayon frais par écran, conservation et cuisson indiquées. |

- **Un seul chariot, une seule caisse** pour les trois boutiques : livraison comptée une fois, téléphone demandé en livraison, position donnée sur une carte ou à la main.
- **Variantes et « Sur commande »** : un produit peut avoir plusieurs formats ; un plat indisponible passe en « Sur commande » (prêt demain) au lieu de disparaître.
- **Le client ne voit jamais le stock** : seulement « + Ajouter » ou « Bientôt de retour ».
- **Sami**, l'assistant du client, est optionnel : il lit le français et un peu de darija (« zouz merguez »), propose, et le client confirme. Rien n'est ajouté sans son accord.
- Mobile : en-tête fixe, onglets du bas, mêmes boîtes et même chariot que sur le bureau.

<img src="docs/captures/entree-telephone-soir.png" alt="L'entrée sur téléphone, le soir, devant le rayon Prêt à cuisiner" width="220">

## Le backoffice

Réservé à l'équipe (comptes de démo en local, non publics) :

- **Commandes** : une liste pour les trois boutiques, avec le contenu exact (boîtes, chariot, variantes), le téléphone masqué et quatre étapes : reçue, en préparation, prête, remise.
- **Catalogue à variantes**, comme en grande surface : rayon › famille › produit › variante (référence, format, prix, prix au kilo, état en vente / sur commande / masquée), recherche, modification groupée, duplication. Chaque enregistrement est un événement du journal en ajout seul ; retirer un produit ne l'efface pas.
- **Rôles et paramétrage à chaud** : cuisine, opérateur, admin ; plafonds de la caisse, seuils de Sami, tout journalisé.
- Cibles tactiles d'au moins 44 px, états toujours doublés d'un libellé.

## En cours

- **Sami reçoit les commandes par téléphone**, avec la voix de Mouna (français et tunisien), puis par le site. Pas encore livré.
- Le modèle de langue de Sami n'est branché à aucun vrai fournisseur : seul un faux fournisseur sert aux tests et à la simulation de l'apprentissage ([`docs/simulation/rapport-sami.md`](docs/simulation/rapport-sami.md)).

L'ancienne cuisine par lots, le moteur « rythme » et le simulateur de lots ont été retirés le 26 décembre 2026 (le commit `1d8abcf` les contient encore).

## Sous le capot

| Couche | Choix |
|---|---|
| Backend | Java 25, Spring Boot 4.2, monolithe modulaire, PostgreSQL, journal d'événements en ajout seul |
| Front | React + TypeScript, SSE pour le temps réel |
| Infra | Docker Compose, GitHub Actions ; démo gratuite sans carte : Cloudflare Pages, Render, Neon ([procédure](docs/deploiement-gratuit.md)) |

Principes : le cœur fonctionne **sans LLM** ; le code déterministe d'abord, un LLM seulement quand les règles ne suffisent pas ([ADR 0015](docs/adr/README.md)) ; horloge injectable ; seuils métier en configuration.

## Lancer le projet

```
docker compose up -d db                          # la base
cd backend && mvn -B verify                      # build + tests (PostgreSQL embarqué)
cd frontend && npm test                          # tests du front
cd backend && mvn -q compile exec:java@sami -Dexec.args="--seed=42 --runs=30 --out=target/simulator"   # simulation de Sami
```

Backoffice local : `http://localhost:8080/kitchen.html`. Pour reprendre le travail : [`docs/REPRISE.md`](docs/REPRISE.md).

## Documents

| Document | Contenu |
|---|---|
| [`SPEC.md`](SPEC.md) | Exigences et plan par tranches |
| [`CLAUDE.md`](CLAUDE.md) | Règles de travail et d'architecture |
| [`docs/adr/`](docs/adr/README.md) | Décisions d'architecture |
| [`docs/PRIORITES.md`](docs/PRIORITES.md) | Ce qui reste à faire, dans l'ordre |
| [`docs/RAPPORT-FINAL.md`](docs/RAPPORT-FINAL.md) | Ce qui est fait, mesuré, limité |
| [`docs/VIDEO.md`](docs/VIDEO.md) | Scénario de la vidéo de démonstration |
| [`design/`](design/README.md) | Maquettes interactives et captures |
| [`docs/stack-java-spring.md`](docs/stack-java-spring.md) | Fonctions Java et Spring retenues |

Palette : bleu porte `#1F4E9C`, marine `#12294D`, crème `#F6F1E6`, vert olive `#86A05B`. Polices : Outfit et DM Sans.
