<div align="center">

# Sahtek

**Ici, tu paies ce que tu manges.**

Resto healthy en ligne : le client compose son repas portion par portion, prix affichés, et commande pour le bureau.
Côté cuisine, un moteur pilote le rush de midi ; un assistant à règles **optionnel** propose, le moteur dispose.

![Données simulées](https://img.shields.io/badge/donn%C3%A9es-simul%C3%A9es-F6F1E6?style=flat-square&labelColor=12294D)
![Livraison](https://img.shields.io/badge/livraison-15%20janvier%202027-1F4E9C?style=flat-square)
![Statut](https://img.shields.io/badge/statut-d%C3%A9mo%20locale%2C%20pas%20encore%20en%20ligne-86A05B?style=flat-square)
![Java](https://img.shields.io/badge/Java-Spring%20Boot-12294D?style=flat-square)
![React](https://img.shields.io/badge/React-TypeScript-1F4E9C?style=flat-square)

<img src="design/captures/1-entree.png" alt="Maquette : l'entrée du resto, porte bleue et ardoise « Ici, tu paies ce que tu manges »" width="720">

<sub>« Sahtek » est un nom provisoire. Projet portfolio : stock, ventes, valeurs nutritionnelles, prix et délais sont tous simulés.</sub>

[Parcours client](#le-parcours-client) · [Côté cuisine](#côté-cuisine) · [Résultats du simulateur](#résultats-du-simulateur) · [Assistant à règles](#assistant-à-règles-optionnel) · [Lancer](#lancer-le-projet) · [Stack](#stack) · [Maquettes](#maquettes) · [Documents](#documents)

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

<img src="design/captures/4-cuisine.png" alt="Maquette d'origine de l'écran cuisine (avant la refonte « le passe »)" width="100%">

<sub>Capture de la première maquette. L'écran codé est la refonte « le passe », validée ensuite.</sub>

- **« Le passe »** : trois colonnes, À lancer / En cuisson / En vitrine, avec le temps avant rupture (« Escalope : plus que 3 commandes à 13 h, lancer un lot »).
- **Mode manuel** (FR-20) : le chef décide, le moteur ne fait que valider ; gestes annulables pendant 8 s, raison facultative, imprévus accessibles à tout moment.
- **Une action principale par carte**, cibles tactiles d'au moins 44 px, états toujours doublés d'un libellé.
- **Rôles et paramétrage à chaud** : cuisine, opérateur, admin ; réglages par portion, plafonds de la caisse, seuils de Sami, tout journalisé.
- Le backoffice reçoit **le même soin de design** que le front client.

## Résultats du simulateur

> **Données simulées.** Volumes, popularité, profils horaires, grill et durées sont des hypothèses, pas des mesures d'un restaurant. Les 31 portions ajoutées après la première version ont des valeurs par défaut non validées ; le simulateur ne tire que 3 portions (escalope, boulgour, méchouia). Détail, graines et configuration : [`docs/simulation/rapport.md`](docs/simulation/rapport.md).

Un service de 180 min, 20 commandes/h puis 50/h pendant le rush, 30 simulations par variante (graines 42 à 71, mêmes demandes pour toutes les variantes). Moyennes par service :

| Variante | Portions manquées | Minutes à zéro | Restes à la fermeture |
|---|---|---|---|
| Baseline : alerte à N restantes | 20,0 (7,2 %) | 23,3 | 36,7 |
| **Moteur « rythme » (défaut)** | **5,3 (1,9 %)** | 7,2 | 78,3 |
| Moteur profil horaire + tendance | 7,5 (2,7 %) | 9,8 | 21,5 |
| Moteur + assistant à règles | 7,6 (2,8 %) | 8,8 | 23,0 |

À lire honnêtement :

- Le moteur « rythme » bat la baseline sur les 30 graines.
- **L'assistant à règles ne bat pas « rythme »** (7,6 contre 5,3 portions manquées). Il est donc **désactivé par défaut**. Son seul gain mesuré : quand le profil horaire est faux de moitié, il manque 11,1 portions contre 17,4 pour profil + tendance seul.
- **« Rythme » laisse plus de restes** à la fermeture (78,3 contre 21,5 pour profil + tendance) : moins de ruptures, mais plus de surproduction.
- Les profils horaires reproduisent la demande simulée, ce qui avantage les politiques qui s'en servent ; les lignes « profil faussé » mesurent l'effet inverse.
- Appels à un LLM dans ces variantes : **0**, tokens : **0**.

Le simulateur de Sami (graines 42 à 71, 600 phrases par simulation, faux fournisseur dont l'exactitude est un réglage) mesure la mécanique d'apprentissage, pas un vrai modèle : voir [`docs/simulation/rapport-sami.md`](docs/simulation/rapport-sami.md).

## Assistant à règles optionnel

- Interface `Recommender` : `RulesRecommender` par défaut et en repli, `AssistantRecommender` en proposition seulement ; `LaunchGuard` valide avant toute action (« l'agent propose, le moteur dispose »).
- Version livrée : règles avancées, **sans LLM ni clé API** (ADR 0013). Résultat de la comparaison ci-dessus : désactivé par défaut (`sahtek.recommendation.assistant.enabled`).
- **Sami** (chat du client) lit le français et un peu de darija avec un parseur à règles, apprend de nouveaux mots avec confirmation du client puis relecture de l'admin (ADR 0019), et dispose d'un repli LLM **branché seulement à un faux fournisseur** dans les tests et le simulateur. Aucun vrai fournisseur n'est branché ; le choix se ferait sur critères de succès, sans favori (ADR 0014).
- Le but technique du backend est la **sobriété en tokens** (ADR 0015, 0023) : le déterministe d'abord, un LLM seulement quand les règles ne suffisent pas, mesuré au simulateur.
- Coupe-circuit et plafond quotidien d'appels : plafond codé (`CappedProviderClient`) ; coupe-circuit Resilience4j seulement si un fournisseur externe est branché un jour.

## Lancer le projet

```
docker compose up -d db                          # la base
cd backend && mvn -B verify                      # build + tests (PostgreSQL embarqué)
cd frontend && npm test                          # tests du front
cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30 --out=target/simulator"   # simulateur
```

Écran cuisine : `http://localhost:8080/kitchen.html` (comptes de démo simulés). Détails dans [`docs/REPRISE.md`](docs/REPRISE.md).

## Ce qui n'est pas en ligne

Le projet **n'est pas déployé** à ce jour. La procédure gratuite sans carte (Cloudflare Pages, Render, Neon) est prête dans [`docs/deploiement-gratuit.md`](docs/deploiement-gratuit.md) mais reste à exécuter. Pas de paiement réel, pas d'intégration de livraison, pas de caisse physique.

## Stack

| Couche | Choix |
|---|---|
| Backend | Java 25, Spring Boot 4.2 (monolithe modulaire : `journal`, `orders`, `catalogstock`, `engine`, `kitchen`, `recommendation`, `learning`, `access`, `settings`, `simulator`), PostgreSQL, journal d'événements en ajout seul |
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
| [`docs/simulation/`](docs/simulation/rapport.md) | Rapports du simulateur (graines et configuration) |
| [`docs/stack-java-spring.md`](docs/stack-java-spring.md) | Fonctions Java et Spring retenues, avec leur justification |

## Statut

Au 23 décembre 2026 : backend, front client (scène, vitrine en direct, boîtes, caisse simulée, mobile), cuisine « le passe » avec mode manuel, assistant à règles, Sami et son backoffice sont codés sur `main`. Reste : validations à l'écran par Mouna, valeurs des 31 portions, déploiement, vidéo. Liste ordonnée : [`docs/PRIORITES.md`](docs/PRIORITES.md). Gel des fonctionnalités le 11 janvier, livraison visée le **15 janvier 2027**.
