# Décisions d'architecture (ADR)

Chaque ADR est court : **contexte, décision, conséquences**, plus les **questions ouvertes** quand le dépôt ne tranche pas (rien n'est inventé). Format : un fichier `NNNN-titre.md`, statut « Acceptée » quand la décision figure déjà dans `SPEC.md` ou `CLAUDE.md`.

Les ADR 0001 à 0009 reprennent la liste du § 9 de `SPEC.md` ; 0010 à 0012 consignent des décisions déjà prises dans la spec (FR-24, FR-32/34/41, règle 4 de `CLAUDE.md`).

| N° | Décision |
|---|---|
| [0001](0001-monolithe-modulaire.md) | Monolithe modulaire plutôt que microservices |
| [0002](0002-journal-evenements-ajout-seul.md) | Journal d'événements en ajout seul |
| [0003](0003-interface-recommender.md) | Interface `Recommender` à deux implémentations |
| [0004](0004-agent-propose-moteur-dispose.md) | Agent en proposition seule, validation par le moteur |
| [0005](0005-strategie-de-repli.md) | Stratégie de repli : coupe-circuit, plafond, mode manuel |
| [0006](0006-scene-illustree-svg-css.md) | Scène illustrée à hotspots (SVG/CSS) plutôt que 3D |
| [0007](0007-sse-stock-en-direct.md) | SSE pour le stock en direct |
| [0008](0008-pas-de-kafka.md) | Pas de Kafka au départ |
| [0009](0009-horloge-injectable.md) | Horloge injectable |
| [0010](0010-stock-invisible-au-client.md) | Le client ne voit jamais le stock |
| [0011](0011-facturation-par-boite.md) | Emballage et livraison facturés par boîte |
| [0012](0012-seuils-metier-en-configuration.md) | Seuils métier en configuration |
| [0013](0013-agent-a-regles-sans-llm.md) | Assistant à règles avancées, sans LLM dans la version livrée |
| [0014](0014-abstraction-fournisseur.md) | Couche d'abstraction du fournisseur, distincte de `Recommender` |
| [0015](0015-sobriete-en-tokens.md) | Sobriété en tokens dès la conception |
| [0016](0016-autonomie-cle-expiree.md) | Autonomie si une clé de fournisseur est expirée ou refusée |
| [0017](0017-politique-de-lancement-par-defaut.md) | Politique de lancement : « rythme » simple par défaut, « profil + tendance » en option |
| [0018](0018-migration-boot-4-java-25.md) | Migration vers Spring Boot 4.2 et Java 25 |
| [0019](0019-sami-auto-apprentissage.md) | Auto-apprentissage de Sami : valider avec le client, corriger la base, LLM en dernier recours |
| [0020](0020-pgvector-pour-sami.md) | pgvector pour Sami : pas maintenant (pg_trgm autorisé pour la relecture) |
| [0021](0021-roles-et-reglages-a-chaud.md) | Rôles du backoffice et réglages à chaud journalisés |
| [0022](0022-hebergement-gratuit-sans-carte.md) | Hébergement gratuit sans carte bancaire, AWS écarté |
| [0023](0023-optimisation-tokens-sami.md) | Optimisation des tokens de Sami : éviter l'appel, réduire l'appel, réduire le prix du token |
| [0024](0024-mode-manuel-et-gestes-annulables.md) | Mode manuel de la cuisine : événements compensatoires, rythme qui expire seul, raison facultative |
| [0025](0025-reglages-par-portion.md) | Réglages par portion saisis à chaud : événements du journal, catalogue en vigueur, portion « validée » |
| [0026](0026-saisie-vocale-des-commandes-telephone.md) | Saisie des commandes par téléphone : voix, moteur remplaçable, données sur l'appareil |

Les données du projet sont **simulées** ; les ADR n'y changent rien.
