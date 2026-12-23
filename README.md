<div align="center">

# Sahtek

**Ici, tu paies ce que tu manges.**

Resto healthy en ligne : le client compose son repas portion par portion, prix affichés, et commande pour le bureau.
Côté cuisine, un moteur pilote le rush de midi ; un assistant à règles **optionnel** propose, le moteur dispose.

![Données simulées](https://img.shields.io/badge/donn%C3%A9es-simul%C3%A9es-F6F1E6?style=flat-square&labelColor=12294D)
![Livraison](https://img.shields.io/badge/livraison-15%20janvier%202027-1F4E9C?style=flat-square)
![Statut](https://img.shields.io/badge/statut-en%20construction-86A05B?style=flat-square)
![Java](https://img.shields.io/badge/Java-Spring%20Boot-12294D?style=flat-square)
![React](https://img.shields.io/badge/React-TypeScript-1F4E9C?style=flat-square)

<img src="design/captures/1-entree.png" alt="Maquette : l'entrée du resto, porte bleue et ardoise « Ici, tu paies ce que tu manges »" width="720">

<sub>« Sahtek » est un nom provisoire. Projet portfolio : stock, ventes, valeurs nutritionnelles, prix et délais sont tous simulés.</sub>

[Parcours client](#le-parcours-client) · [Côté cuisine](#côté-cuisine) · [Assistant à règles](#assistant-à-règles-optionnel) · [Stack](#stack) · [Maquettes](#maquettes) · [Documents](#documents)

</div>

---

## Le parcours client

| | Étape | Ce qui se passe |
|:-:|---|---|
| 1 | **Entrée** | Scène illustrée, la caméra avance vers la porte. |
| 2 | **Vitrine** | Portions présentées comme en pâtisserie, recherche, quantités en grammes ou en pièces, protéines et IG indicatifs. |
| 3 | **Tapis roulant** | Les portions vont dans des boîtes (une par personne, nommables), glisser-déposer possible. |
| 4 | **Sami** *(optionnel)* | Commande en texte libre, en français avec un peu de darija (« zouz merguez »). Il propose, le client confirme. |
| 5 | **Caisse** | Livraison ou à emporter, sous-total par boîte (emballage et part de livraison compris), paiement simulé. |

> **Le client ne voit jamais le stock.** Seulement « + Ajouter » ou « Bientôt de retour ». Seul le chef voit les chiffres.

## Côté cuisine

<img src="design/captures/4-cuisine.png" alt="Maquette : écran cuisine avec lots à lancer, vitrine et commandes" width="100%">

- **Alertes** sur le temps avant rupture (ex. « Escalope : plus que 3 commandes à 13 h, lancer un lot »).
- **Minuteurs de fraîcheur**, confirmation « lancé » puis « prêt ».
- **Une action principale par carte**, gros boutons, états toujours doublés d'un libellé.
- Le backoffice reçoit **le même soin de design** que le front client.

## Assistant à règles optionnel

- Interface `Recommender` : `RulesRecommender` par défaut, `AgentRecommender` en proposition seulement.
- Version livrée : assistant à règles avancées, sans LLM ni clé API (ADR 0013).
- Coupe-circuit et plafond quotidien d'appels : prévus seulement si un fournisseur externe (LLM) est branché plus tard ; si sa clé est épuisée ou refusée, tout continue à fonctionner avec les règles et les formulaires.

## Stack

| Couche | Choix |
|---|---|
| Backend | Java 25, Spring Boot 4.2 (monolithe modulaire), PostgreSQL |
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
| [`docs/stack-java-spring.md`](docs/stack-java-spring.md) | Fonctions Java et Spring retenues, avec leur justification |

## Statut

Code en construction (backend, front, simulateur, assistant Sami par règles). Reste à faire : voir [`docs/PRIORITES.md`](docs/PRIORITES.md). Livraison visée : **15 janvier 2027**.
