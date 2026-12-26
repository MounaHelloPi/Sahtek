# Priorités (état au 25 décembre 2026)

> **26 déc. 2026 : le moteur, « Lancer un lot » et le simulateur de lots ont été retirés** (backoffice centré sur commandes et catalogue à variantes). Les points ci-dessous sur le moteur, le mode manuel, l'assistant du moteur et le rapport du simulateur de lots sont **abandonnés** ; reste : choix d'une variante côté client, « Sur commande », README et vidéo à jour. Retour possible : commit `1d8abcf`.

Liste unique et ordonnée de ce qui reste à faire. Elle remplace les listes dispersées dans `docs/REPRISE.md` (« Ce qui reste ouvert », « Prochaine étape ») et dans les notes de tranche. Ordre de Mouna (21 déc.), mis à jour avec ce qui est fusionné. Toutes les données du projet sont **simulées**. Échéances : gel des fonctionnalités le **11 janvier 2027**, livraison le **15 janvier 2027**.

Vocabulaire : « tranche N » = les tranches de `SPEC.md` § 10. L'auto-apprentissage de Sami a ses propres étapes (`docs/sami-auto-apprentissage.md`), appelées ici **Sami, étape 1 à 4**, pour ne pas les confondre avec la tranche 4 (mode manuel).

## Déjà fait (sur `main`)

Tranches 1 et 2 (squelette, moteur « rythme », simulateur). Tranche 3 côté code (scène, hotspots FR-1b, vitrine en direct, caisse, mobile, son de la caisse branché). Chat de Sami par règles. Rôles du backoffice et paramétrage à chaud (ADR 0021). Sami, étapes 1 à 3 (ADR 0019). Préparation du déploiement gratuit (ADR 0022). Migration Java 25 / Boot 4.2 (ADR 0018).

## Fait le 24 décembre

- **Démo en ligne** : <https://sahtek-byv.pages.dev> (Cloudflare Pages, Render, Neon), mise en ligne automatique après CI verte (PR 53). Corrections du site hébergé (PR 58 à 62).
- **Deuxième boutique, repas prêts à cuire** : entrée « panorama de la journée », rayon frais à 25 plats, chariot, caisse unique, commandes en deux blocs en cuisine, suggestion de Sami à la caisse (PR 51 à 57, 63 à 66).
- PR 31, 32, 33 fusionnées.

## En cours

- **Mise en page mobile du rayon frais** (PR 67, 68) : en cours de validation par Mouna, pas à présenter comme livrée.
- **Chariot unique côté cuit** : codé, non fusionné, à discuter avec Mouna.
- Backoffice des deux boutiques, style « Clair » (maquette validée le 24 déc.) : code à faire.

## À faire par Mouna (bloquant ou à décider)

1. Déposer `frontend/public/sounds/cash-register.mp3` (le dossier n'existe pas encore ; source et licence : `design/CREDITS.md`).
2. Valider FR-1 à FR-5 à l'écran (scène, hotspots, caisse), et la version mobile sur téléphone (PR 26).
3. Valider une à une les 9 corrections de la relecture UI (`ux-mobile/relecture-non-appliquee.md`) et les suggestions du rapport QA (`qa-ux/`). Rien n'est appliqué sans sa validation.
4. ~~Créer les comptes Neon, Render, Cloudflare Pages~~ : fait le 24 déc. (site en ligne). Reste : choisir `SAHTEK_ADMIN_PIN`.
5. Remplacer le faux numéro `+216 71 000 000` (FR-47).
6. Valider les valeurs opérationnelles des 27 portions ajoutées (stock, seuils, lots, délais : valeurs par défaut simulées). **Saisie codée** (Paramétrage > Portions, FR-55, ADR 0025) : il reste à les relire et les valider à l'écran.
7. ~~Arabe et « Mrigel »~~ : tranché le 23 déc. Pas de lettres arabes avant la livraison (FR-40 mis à jour) ; « Mrigel » gardé.
8. ~~Plafond de quantité à la caisse~~ : décidé le 23 déc., 20 boîtes par commande et 10 éléments par boîte par défaut, réglables dans le paramétrage de la cuisine (le relevé QA a passé 61 escalopes). Lecture à confirmer : 10 par boîte ou 10 par plat. **Fait** (PR 35, 23 déc.) : plafonds en configuration et dans le paramétrage de la cuisine, vérifiés par le serveur. Reste à vérifier à l'écran : le front affiche-t-il la limite ?
9. ~~Calendrier de la bêta~~ : validé le 23 déc. Proches vers le 5 janvier, partage public (LinkedIn) ensuite. (Le gel du 11 janvier est abandonné, Mouna, 26 déc.)

## À coder, dans l'ordre

1. ~~**Sami, étape 4**~~ : fait le 23 déc. (PR de l'étape 4) : `ProviderClient` branché à Sami avec faux fournisseur (`kind: FAKE`), cache exact, plafonds, événements `SAMI_PHRASE_INTERPRETED` et `SAMI_LLM_CALLED`, simulateur de Sami (`docs/simulation/rapport-sami.md`). Reste, plus tard : cache sémantique et distillation (ADR 0023).
2. **Rapport du simulateur à regénérer** (fait le 23 déc. avec gaspillage et grill, valeurs par défaut non validées) après validation des valeurs du point 6 ci-dessus (rapport actuel : catalogue d'origine, seules 3 portions tirées). Règle 5 : pas de chiffre sans graine et configuration.
3. **Tranche 4, mode manuel et écran cuisine « le passe »** (FR-20) : maquette B validée par Mouna le 23 déc. (trois colonnes, bascule manuel/assistant, rythme attendu, taille de lot, imprévus à tout moment, annulation 8 s, raison facultative). **Codé le 23 déc.** (PR 37 raison facultative, PR 38 backend, PR du front « le passe » avec l'onglet Commandes). Reste : validation à l'écran par Mouna (tablette et téléphone) ; l'assistant du moteur lui-même reste la tranche 5.
4. **Tranche 5, assistant du moteur** (FR-16 à FR-19, FR-22) : **codée le 23 déc.** (interface `Recommender`, `RulesRecommender`, `AssistantRecommender` branché sur le mode « Assistant », `LaunchGuard`, rapport de comparaison régénéré). Décision de Mouna (23 déc.) : l'assistant ne bat pas « rythme » (7,6 contre 5,3 portions manquées par service, `docs/simulation/rapport.md`), il est donc **désactivé par défaut** (`sahtek.recommendation.assistant.enabled`) et aucune explication n'est affichée. Le libellé de la cuisine est devenu « Propositions du moteur » (décision de Mouna, 23 déc.). Description d'origine : `AgentRecommender` à règles avancées, comparaison baseline / moteur / moteur + assistant. Le module `recommendation` existe déjà (parseur de Sami) mais pas le `Recommender` du moteur. Coupe-circuit Resilience4j : seulement si un fournisseur externe est branché.
5. **Tranche 7, livraison** : déploiement gratuit **fait** (24 déc.), README et rapport final **mis à jour le 25 déc.** (deuxième boutique, lien de démo), vidéo à tourner. Avant la livraison : profil `production` (pas de comptes de démo), vrai numéro.

## Petits écarts connus (à caser quand c’est utile, sans bloquer la suite)

- Chat de Sami : vitrine à 5 colonnes quand il est ouvert (FR-37, changement de mise en page : à valider par Mouna avant code). Fait : fermeture au changement de zone, vignette grisée si Sami est indisponible (FR-46f).
- Backoffice : ~~réglages par portion~~ (fait le 23 déc., Paramétrage > Portions, FR-55, ADR 0025). ~~Seuils de Sami modifiables à chaud~~ : fait le 23 déc. (groupe « Sami : compréhension et apprentissage » du Paramétrage, admin seulement ; limites de messages du chat restent dans le fichier).
- Caisse mobile : sections repliables (pas faites).
- Simulateur : la limite de lots simultanés au grill, le gaspillage (portions jetées et restes à la fermeture) et l'attente des lots au grill sont **mesurés** depuis le 23 déc. (`docs/simulation/rapport.md`, section « Limite de lots simultanés au grill »). Les valeurs sont des hypothèses en configuration (`grill-portions`, `grill-max-concurrent-batches`, durée de qualité de la cuisine) à faire valider par un chef ; le tableau principal reste sans limite. Résultat : « rythme » reste la meilleure politique à 3, 2 et 1 lot simultané ; il laisse en revanche plus de restes (78 contre 21 pour profil + tendance). Reste : demande en escalier au début du rush ; l'attente d'un client n'est pas simulée.
- Règle 1 de `CLAUDE.md` (« aucun module hors `recommendation` n'importe le client LLM ») : vérifié à l'étape 4 : le package `learning` n'importe pas le client LLM, et une règle ArchUnit l'impose à tout module hors `recommendation`.

## Plus tard (la date du 15 janvier 2027 est abandonnée)

Scène 3D (tranche 6). Cache sémantique et distillation (ADR 0023). pgvector, écarté pour l'instant (ADR 0020).
