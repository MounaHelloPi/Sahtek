# ADR 0020 — pgvector pour l'auto-apprentissage de Sami : pas maintenant

**Statut :** Acceptée (décision : pas de pgvector pour l'instant ; pg_trgm autorisé pour la relecture ; note demandée par Mouna le 21 déc. 2026, fusionnée par la PR 23).

## Contexte
L'auto-apprentissage de Sami (ADR 0019) doit rapprocher un mot inconnu d'une portion du catalogue et regrouper des variantes d'écriture dans la file de relecture. pgvector (type `vector`, recherche par similarité sur des embeddings) est une piste. Contraintes : déterministe d'abord, LLM seulement si pertinent, coût en tokens comme critère (règle 9, ADR 0015), même distance avec tous les fournisseurs (ADR 0014), tests PostgreSQL sans Docker (`mvn -B verify`).

## Ce qui a été vérifié
- Le dépôt teste avec `io.zonky.test:embedded-postgres:2.2.3` ; son `pom.xml` n'impose pas de version de binaires, donc c'est la 14.25 par défaut (vérifié dans le POM de la bibliothèque), alors que `docker-compose.yml` lance `postgres:16`. Écart déjà présent, sans lien avec pgvector.
- J'ai ouvert le paquet de binaires 14.25 : il contient **`pg_trgm`, `fuzzystrmatch` et `unaccent`**, et **pas `vector`**.
- Le catalogue de Sami compte quelques dizaines de portions et quelques centaines d'alias : il tient en mémoire.

## Comparaison

| Critère | Distance d'édition en Java (déjà dans le parseur) | `pg_trgm` | pgvector + embeddings |
|---|---|---|---|
| Déterministe, 0 token | Oui | Oui | Non : il faut un modèle d'embeddings (hébergé ou local) pour chaque mot inconnu |
| Rattrape fautes et variantes d'écriture latine (« boulgur », « meshouia ») | Oui | Oui, avec index sur la table de candidates | Oui, mais sans garantie sur le darija en lettres latines (variantes non standardisées) : à mesurer, pas à supposer |
| Rattrape des synonymes (sens, pas orthographe) | Non | Non | **Oui, c'est son seul vrai gain** |
| Reproductibilité des tests et du simulateur (NFR-5) | Totale | Totale | Dépend du modèle : version figée, ou faux adaptateur |
| Neutralité fournisseur (ADR 0014) | Sans objet | Sans objet | Impose un choix de modèle d'embeddings, donc de fournisseur ou de modèle local |
| Tests sans Docker | Oui | Oui (extension livrée avec zonky) | **Non** : `CREATE EXTENSION vector` échoue sur le Postgres embarqué |
| Infrastructure | Aucune | `CREATE EXTENSION pg_trgm` | Image `pgvector/pgvector` en local, extension à vérifier chez Neon au déploiement (AWS écarté, ADR 0022) |
| Échelle | Largement suffisante | Largement suffisante | Pensé pour des millions de vecteurs, inutile ici (un parcours exact suffirait) |

## Décision
1. **Ne pas introduire pgvector maintenant.** Le seul gain (les synonymes) ne justifie ni un modèle d'embeddings, ni des tokens, ni la perte des tests sans Docker.
2. **Rapprochement de mots** : distance d'édition en Java dans le parseur pur (déjà prévue, § 3 du document de conception). C'est la voie par défaut.
3. **Relecture** : `pg_trgm` est autorisé, derrière un seul accès du module `recommendation`, pour regrouper les candidates proches dans l'écran de relecture. À n'ajouter que si le regroupement en Java devient lent ou compliqué ; la migration crée l'extension, qui existe dans les tests.
4. **Les synonymes** passent par le repli LLM borné (ADR 0019 § 6) : payés une fois, puis appris par le client et la relecture. C'est moins cher qu'un embedding systématique.
5. **Condition pour rouvrir** : après la première mesure du simulateur, si les mots non résolus restent nombreux **et** viennent surtout de synonymes (pas d'orthographe), on étudie pgvector. Aucun seuil chiffré n'est fixé ici : il viendra de la mesure (règle 5).

## Si pgvector est un jour retenu
- Derrière une interface (par exemple `WordSimilarity`) ; implémentation en mémoire pour les tests et le simulateur, implémentation pgvector seulement en intégration.
- Migration isolée et conditionnelle : un `CREATE EXTENSION vector` dans la chaîne commune casserait tous les tests sur Postgres embarqué.
- Embeddings du catalogue calculés une fois et mis en cache ; embedding de requête compté dans le budget de tokens, avec le plafond et le cache de l'ADR 0015 ; modèle choisi sur critères de succès, aucun préféré d'office.

## Conséquences
- Aucune dépendance ni infrastructure ajoutée ; les tests restent sans Docker.
- On renonce, pour l'instant, au rapprochement de sens sans appel LLM.
