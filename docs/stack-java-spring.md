# Fonctions Java et Spring retenues

Liste courte, avec une justification d'une ligne chacune. « Utilisé » : déjà dans le code. « Prévu » : retenu, pas encore codé (tranche indiquée). Une fonction qui ne sert pas à un besoin du projet n'est pas ajoutée pour faire moderne.

| Fonction | Statut | Pourquoi |
|---|---|---|
| Records | Utilisé | Événements, requêtes, métriques et paramètres sont des données immuables : moins de code, pas de setters. |
| Interfaces scellées (`sealed`) | Prévu (tranche 4-5) | Modéliser les décisions de cuisine et les propositions comme un ensemble fermé, vérifié à la compilation. |
| `switch` par motifs | Prévu (tranche 4-5) | Traiter chaque type d'événement ou de proposition sans oubli, le compilateur signale le cas manquant. |
| Threads virtuels | Prévu (si mesuré utile) | Servir les flux SSE de stock en direct sans pool de threads à régler ; on l'active seulement si le simulateur ou une mesure le justifie. |
| Flyway | Utilisé | Schéma de la base versionné et rejouable, dont le journal en ajout seul (ADR 0002). |
| Spring Cache + Caffeine | Prévu (si un adaptateur externe existe) | Cache des réponses pour la sobriété en tokens (ADR 0015) ; inutile tant que l'assistant est à règles. |
| Actuator + Micrometer | Prévu (tranche 7) | Santé et métriques d'exécution pour le déploiement, et mesures par adaptateur (appels, tokens, coups de cache). |
| ArchUnit | Utilisé | Fait respecter les dépendances entre modules, l'horloge injectable et, plus tard, l'isolement des fournisseurs (ADR 0014). |
| SSE (`SseEmitter`) | Prévu (tranche 3) | Pousser le stock en direct à la vitrine, plus simple qu'un WebSocket pour un flux à sens unique (ADR 0007). |

Écartés pour l'instant : Spring AI (comparaison prévue, voir la question ouverte de l'ADR 0014) et Kafka (ADR 0008).
