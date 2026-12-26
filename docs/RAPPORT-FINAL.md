# Rapport final : Sahtek

> **Toutes les données de ce projet sont simulées** : stock, ventes, clients, valeurs nutritionnelles, prix, délais, profils horaires. Aucune commande réelle, aucun paiement réel. Version rédigée le 23 décembre 2026, mise à jour le 25 décembre 2026 (deuxième boutique, démo en ligne), à partir de l'état de `main` ; à relire et compléter avant la livraison du 15 janvier 2027 (voir « Ce qui manque »).

> **Mise à jour du 26 décembre 2026.** Le backoffice est désormais centré sur les commandes et un catalogue à variantes. La cuisine « le passe », le mode manuel, le moteur « rythme », l'assistant à règles du moteur et le simulateur de lots ont été retirés (commit de retour : `1d8abcf`). Les lignes « Moteur », « Simulateur » et « Cuisine » ci-dessous et les chiffres de portions manquées décrivent cette version précédente ; ils ne sont plus reproductibles sur `main`. La simulation de Sami reste.

## 1. Le projet en bref

Sahtek est un resto healthy en ligne « paie ce que tu manges » : le client compose son repas portion par portion, voit les prix, commande pour le bureau. Côté cuisine, un moteur surveille le stock de la vitrine et dit quand lancer un lot avant la rupture pendant le rush de midi. Un assistant à règles, optionnel, peut proposer ; le moteur valide. Une deuxième boutique vend des repas préparés **prêts à cuire** (rayon frais, chariot). Projet portfolio. **Démo en ligne : <https://sahtek-byv.pages.dev>** (données simulées).

Contraintes de départ (`CLAUDE.md`) : le cœur marche sans LLM ; l'agent propose, le moteur dispose ; horloge injectable ; seuils métier en configuration ; aucun chiffre sans graine et configuration ; le client ne voit jamais le stock.

## 2. Ce qui est fait (sur `main`)

| Domaine | État |
|---|---|
| Journal et stock | Journal d'événements en table PostgreSQL en ajout seul (ADR 0002) ; stock et métriques reconstruits depuis lui. |
| Moteur | Politique « rythme » par défaut, « profil horaire + tendance » en option (ADR 0017), garde-fous `LaunchGuard`. |
| Simulateur | Graines, baseline contre moteur, sensibilité fenêtre/marge, limite de lots du grill, gaspillage. |
| Front client | Entrée « panorama de la journée » (choix de la boutique), vitrine en direct (SSE), boîtes et tapis, caisse simulée avec reçu par boîte, mobile. |
| Boutique prête à cuire | 25 plats en 5 rayons (poulet, viandes, brik danouni et farces, végétarien, soupes), rayon frais ouvert, chariot, caisse unique avec les boîtes (livraison comptée une fois, téléphone et position), suggestion de Sami à la caisse, commandes en deux blocs en cuisine. Plats, prix et durées simulés, en configuration. Même règle de stock invisible. |
| Cuisine | Écran « le passe » (3 colonnes), mode manuel annulable, rôles, paramétrage à chaud, réglages par portion. |
| Assistant | `Recommender`, `RulesRecommender`, `AssistantRecommender` à règles (ADR 0013), désactivé par défaut. |
| Sami | Chat à règles (français et un peu de darija), auto-apprentissage avec relecture admin (ADR 0019), backoffice d'entraînement, repli LLM branché à un **faux fournisseur** seulement. |
| Infra | CI GitHub Actions, Docker Compose, **démo en ligne** gratuite (Cloudflare Pages, Render, Neon) depuis le 24 déc. 2026, redéployée automatiquement après CI verte. Le serveur s'endort : premier chargement lent. |

Les décisions structurantes sont dans [`docs/adr/`](adr/README.md) (25 ADR).

## 3. Résultats du simulateur

Source : [`docs/simulation/rapport.md`](simulation/rapport.md). Commande : `cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30"`, configuration de `application.yml` au moment de la génération.

**Scénario.** Service de 180 min, 20 commandes/h hors rush, 50/h entre les minutes 60 et 120, 3 portions par commande, réaction de la cuisine 2 min. 30 simulations par variante, graines 42 à 71, même demande pour chaque variante d'une même graine. Seules 3 portions sont tirées (escalope 0,40, boulgour 0,35, méchouia 0,25) ; les 31 autres ont des valeurs par défaut non validées.

| Variante | Manquées | Part manquée | Minutes à zéro | Lots | Restes à la fermeture |
|---|---|---|---|---|---|
| Baseline : alerte à N restantes | 20,0 | 7,2 % | 23,3 | 15,8 | 36,7 |
| Moteur « rythme » (défaut) | 5,3 | 1,9 % | 7,2 | 11,0 | 78,3 |
| Moteur profil + tendance | 7,5 | 2,7 % | 9,8 | 44,4 | 21,5 |
| Moteur + assistant à règles | 7,6 | 2,8 % | 8,8 | 43,2 | 23,0 |
| Profil + tendance, profil × 0,5 | 17,4 | 6,3 % | 21,6 | 42,5 | 18,7 |
| Assistant, profil × 0,5 | 11,1 | 4,0 % | 12,0 | 42,7 | 23,2 |

Comparaisons appariées (portions manquées, 30 graines) : « rythme » fait mieux que la baseline sur 30 graines ; profil + tendance fait mieux que la baseline sur 29 et moins bien sur 1 ; profil + tendance fait moins bien que « rythme » sur 17 graines, mieux sur 9, à égalité sur 4.

### Ce qui joue en faveur du moteur

- Il divise les portions manquées par environ 3,8 par rapport à la baseline (5,3 contre 20,0), sur les graines et l'hypothèse de demande ci-dessus.
- « Rythme » est volontairement simple (choix de Mouna : un algorithme stable plutôt qu'un algorithme fin qui peut diverger) et reste le meilleur quand le grill limite les lots simultanés à 3, 2 ou 1.

### Ce qui joue contre, dit tel quel

- **L'assistant à règles ne bat pas « rythme »** : 7,6 portions manquées contre 5,3. Il est désactivé par défaut. Son seul avantage mesuré est de limiter les dégâts quand le profil horaire est faux de moitié (11,1 contre 17,4 pour profil + tendance seul). Quand le profil est trop haut (× 1,5), il fait moins bien que profil + tendance sur 20 graines (6,9 contre 3,6).
- **« Rythme » laisse plus de restes** : 78,3 portions à la fermeture contre 21,5 (profil + tendance). Il évite les ruptures en produisant plus. Compte tenu de l'hypothèse que tout reste est jeté, le gaspillage réel dépend du restaurant.
- **Les profils horaires reproduisent la demande simulée** : les variantes qui les utilisent sont avantagées. Les lignes « profil faussé » mesurent le cas inverse.
- **Grill limité** : à 2 lots simultanés, profil + tendance passe à 23,3 portions manquées ; à 1 lot, « rythme » monte à 9,5 et profil + tendance à 60,7. Limite et portions concernées (escalope, méchouia) sont des hypothèses.
- **Non simulés** : l'attente d'un client, la demande en escalier au début du rush, de vraies habitudes de commande.
- Les colonnes de stock moyen additionnent aussi des portions jamais vendues dans le scénario : à comparer entre variantes seulement.

### Sobriété en tokens (but technique du backend)

Dans toutes les variantes du moteur : **0 appel à un LLM, 0 token, 100 % des décisions sans LLM** (ADR 0015). C'est vrai par construction (aucun fournisseur branché), pas un résultat de mesure sur un vrai modèle.

Pour Sami, [`docs/simulation/rapport-sami.md`](simulation/rapport-sami.md) (graines 42 à 71, 600 phrases par simulation, 80 clients fictifs) :

| Variante | Comprises | Après question | Non résolues | Appels LLM | Tokens par phrase |
|---|---|---|---|---|---|
| Règles seules | 83,4 % | 23,3 % | 16,6 % | 0 | 0 |
| + apprentissage | 83,5 % | 22,1 % | 16,5 % | 0 | 0 |
| + apprentissage + repli LLM (faux fournisseur) | 95,0 % | 33,1 % | 5,0 % | 55,5 | 24,6 |

Limites : le faux fournisseur répond juste sur 80 % des formes éloignées, c'est un **réglage**, pas une mesure ; les tokens sont estimés à 4 caractères par token ; les fautes sont fabriquées par des règles simples ; l'admin est supposé toujours juste. Ces chiffres valident la mécanique (cascade, cache, plafonds, promotion), **pas la qualité d'un vrai modèle**. Part des phrases lues sans question : 60,5 % au premier quart, 66,5 % au dernier avec repli, 65,0 % sans repli : le coût baisse avec l'usage, légèrement.

## 4. Décisions et leçons

- **Pas de LLM dans la version livrée** (ADR 0013), contre la recommandation initiale de Claude d'utiliser une API ; la comparaison honnête donne raison au déterministe sur ce problème.
- **Neutralité entre fournisseurs** (ADR 0014) : aucun n'est favorisé, Anthropic compris ; un choix se ferait sur critères de succès. Question ouverte : Spring AI ou adaptateur écrit à la main.
- **Un assistant n'est pas toujours utile** : le garder désactivé et le dire est plus honnête que de le mettre en avant.
- **Design validé avant code** : cuisine, mode manuel, backoffice de Sami et réglages par portion ont chacun eu une maquette validée par Mouna avant d'être codés. Nuance : l'écran cuisine d'origine a été refait entièrement.
- Migration Spring Boot 4.2 / Java 25 en cours de route (ADR 0018) : simulateur identique avant et après.

## 5. Ce qui manque ou reste à valider

- **Boutique prête à cuire, à terminer** : mise en page mobile du rayon frais en cours de validation par Mouna ; « chariot unique côté cuit » codé mais non fusionné (à discuter) ; pas de rayon poissons, de glisser-déposer du frigo ni de réglage des plats en backoffice ; **pas essayée dans un vrai navigateur à la fusion**. Les 25 plats, prix et durées sont des valeurs simulées.
- **Valeurs des 27 portions ajoutées** (stock, seuils, lots, délais) : non validées. Le rapport actuel les inclut avec des valeurs par défaut ; à régénérer après validation.
- **En ligne mais en démo** : comptes de démo à retirer (profil `production`), `SAHTEK_ADMIN_PIN` à choisir, offres gratuites avec veille du serveur.
- Numéro de téléphone fictif à remplacer avant la livraison.
- Validation à l'écran de la cuisine, du mobile et des points de la relecture QA.
- Arabe (FR-40) reporté ; vitrine à 5 colonnes avec chat ouvert à valider ; caisse mobile à sections repliables non faite.
- Aucun test avec de vrais utilisateurs ni de vrais chefs ; bêta prévue vers le 5 janvier.
- Hors périmètre : livraison réelle, paiement réel, caisse physique, design et stock d'emballage. Après le 15 janvier : scène 3D, cache sémantique, pgvector (écarté, ADR 0020).
- Tous les seuils métier sont des hypothèses en configuration (règle 4), à ajuster avec un professionnel.

## 6. Reproduire

```
cd backend && mvn -B verify
cd backend && mvn -q compile exec:java -Dexec.args="--seed=42 --runs=30 --out=target/simulator"
cd backend && mvn -q compile exec:java@sami -Dexec.args="--seed=42 --runs=30"
cd frontend && npm test
```

Les rapports commités sont dans `docs/simulation/` ; en cas d'écart, la graine et la configuration indiquées en tête de chaque rapport font foi.
