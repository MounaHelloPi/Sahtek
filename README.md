# Sahtek (nom provisoire)

Resto healthy « **paie ce que tu manges** » : le client compose son repas portion par portion, prix affichés, et commande en ligne pour le bureau. Côté cuisine, un moteur pilote le rush de midi (alertes de rupture, fraîcheur, lots à lancer) ; un agent IA **optionnel** propose, le moteur valide.

> Projet portfolio. **Toutes les données sont simulées** (stock, ventes, valeurs nutritionnelles, prix, délais).

## Le parcours client

1. **Entrée** : scène illustrée, la caméra avance vers la porte.
2. **Vitrine** : portions présentées comme en pâtisserie, recherche, quantités en grammes ou en pièces, protéines et IG indicatifs.
3. **Tapis roulant** : les portions vont dans des boîtes (une par personne, nommables), glisser-déposer possible.
4. **Sami, l'assistant de commande** (optionnel) : commande en texte libre, en français avec un peu de darija (« zouz merguez »). Il propose, le client confirme.
5. **Caisse** : livraison ou à emporter, sous-total par boîte (emballage et part de livraison compris), paiement simulé.

Le client ne voit jamais le stock : seulement « + Ajouter » ou « Bientôt de retour ».

## Côté cuisine

- Alertes sur le temps avant rupture (ex. « Escalope : plus que 3 commandes à 13 h, lancer un lot »).
- Minuteurs de fraîcheur, confirmation « lancé » puis « prêt ».
- Le backoffice reçoit le même soin de design que le front client.

## Agent IA optionnel

- Interface `Recommender` : `RulesRecommender` par défaut, `AgentRecommender` en proposition seulement.
- Coupe-circuit et plafond quotidien d'appels : si la clé API est épuisée, tout continue à fonctionner avec les formulaires.

## Stack prévue

- Java, Spring Boot (monolithe modulaire), PostgreSQL
- React + TypeScript, SSE pour le temps réel
- Docker Compose, GitHub Actions, AWS en dernière étape

## Maquettes

| Entrée | Vitrine | Caisse |
|---|---|---|
| ![Entrée](design/captures/1-entree.png) | ![Vitrine](design/captures/2-vitrine.png) | ![Caisse](design/captures/3-caisse.png) |

![Cuisine](design/captures/4-cuisine.png)

Sources et détails dans [`design/`](design/README.md).

## Documents

- [`SPEC.md`](SPEC.md) : exigences fonctionnelles et non fonctionnelles, plan par tranches.
- [`CLAUDE.md`](CLAUDE.md) : règles de travail et d'architecture du projet.

## Statut

Conception et maquette interactive en cours. Livraison visée : 15 janvier 2027.
