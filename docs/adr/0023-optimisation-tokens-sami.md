# ADR 0023 — Optimisation des tokens de Sami : éviter l'appel, réduire l'appel, réduire le prix du token

**Statut :** Proposée (en attente de relecture par Mouna). Complète l'[ADR 0015](0015-sobriete-en-tokens.md) (principes) et l'[ADR 0019](0019-sami-auto-apprentissage.md) (le LLM est un repli borné) ; ne les remplace pas.

## Contexte
Le but technique du backend est de dépenser le moins de tokens possible (règle 9 de `CLAUDE.md`). La version livrée n'appelle aucun LLM (ADR 0013). Cet ADR fixe l'ordre des techniques à appliquer le jour où un fournisseur est branché derrière `ProviderClient` (ADR 0014), pour que Sami reste sobre. Il est neutre : aucun fournisseur, Anthropic compris, n'est recommandé ; les critères de succès de l'ADR 0014 tranchent. **Toutes les valeurs ci-dessous sont des hypothèses**, à régler en configuration (règle 4) et à valider sur le simulateur (règle 5) ; aucune n'est mesurée.

## Décision
Trois familles, de la moins chère à la plus chère. On n'en passe à la suivante que si la précédente ne suffit pas.

### 1. Éviter l'appel
1. **Cascade.** Règles et lexique appris d'abord, puis question au client (ADR 0019), et seulement ensuite LLM. Le LLM n'est jamais le premier maillon.
2. **Cache exact.** Clé = mot ou segment normalisé (minuscules, accents, ponctuation) + version du catalogue + version du prompt. La version du lexique n'en fait pas partie (choix de l'étape 4, 23 déc. 2026) : la réponse du LLM n'en dépend pas, et l'inclure viderait le cache à chaque mot promu. Elle reste dans `SAMI_PHRASE_INTERPRETED`. Même clé, aucune requête. Sert aussi au rejeu reproductible du simulateur (ADR 0015). Durée de vie et taille : configuration.
3. **Cache sémantique, en dernier dans cette famille.** Réponse réutilisée si une entrée voisine (distance sous un seuil) a déjà été résolue. Risque de fausse correspondance : réponse présentée au client comme une hypothèse, jamais appliquée seule. pgvector reste écarté (ADR 0020) ; une première version peut s'appuyer sur pg_trgm. À n'activer que si la mesure montre un gain net sur le cache exact.

### 2. Réduire les tokens par appel
4. **Prompt stable et court**, versionné ; la partie fixe en tête (utile aux caches de préfixe, quand un fournisseur en offre).
5. **Contexte minimal** : le mot ou segment inconnu et les noms du catalogue concernés, jamais la phrase entière ni l'historique (cohérent avec la vie privée de l'ADR 0019).
6. **Sortie structurée courte** : identifiant de portion ou « inconnu », validée contre le catalogue ; pas de texte libre, pas d'explication. Raisonnement approfondi désactivé par défaut (ADR 0015).
7. **Compression d'historique** : si une conversation doit être transmise, résumé déterministe des mentions déjà résolues plutôt que les messages.
8. Budget d'entrée et de sortie par appel, en configuration ; un test échoue au dépassement (ADR 0015).

### 3. Réduire le coût par token
9. **Petit modèle d'abord**, plus grand seulement si le résultat est invalide. Choix par configuration et par critères de succès.
10. **Lot (batch)** pour tout ce qui n'est pas direct, par exemple l'aide à la relecture des candidates du backoffice ; jamais pour une phrase de client en attente.
11. **Distillation, en dernier.** Les mots résolus et relus par l'administrateur forment un jeu d'exemples pour un modèle plus petit ou une règle de plus. **Extension après le 15 janvier 2027** (gel du 11 janvier). Les exemples darija doivent être relus par Mouna avant tout usage.

## Ordre d'implémentation proposé
cascade → cache exact → sortie structurée → cache sémantique → distillation. Les points 4 à 6 et 8 sont des conditions de la première version de l'adaptateur ; 9 et 10 viennent avec lui si le fournisseur choisi les permet.

## Métrique
**Coût moyen par commande correctement comprise** = (tokens d'entrée × prix d'entrée + tokens de sortie × prix de sortie, selon le fournisseur configuré) / commandes dont les mentions ont été confirmées par le client sans correction. Décomposée en part des phrases résolues sans appel, taux de coups de cache et tokens par appel. Données : `SamiPhraseInterpreted` (niveau de confiance, source RULES / LEARNED / LLM, résultat confirmé ou corrigé) et `SamiLlmCalled` (tokens d'entrée et de sortie, coup de cache oui/non, issue), déjà prévus par `docs/sami-auto-apprentissage.md` § 6 et non codés à ce jour (tranche 4). Le rapport du simulateur donne graine et config avec chaque chiffre ; sans fournisseur, la mesure vaut zéro et le dit.

## Conséquences
- Le gain de chaque technique se mesure séparément : on ne garde que ce qui baisse la métrique.
- Les prix par token ne sont jamais écrits en dur ; ils viennent de la configuration du fournisseur.
- Un cache sémantique ou un modèle distillé ajoute un risque d'erreur ; la validation par le client et par le moteur (ADR 0004) le contient.
- Avant tout LLM branché, rien de cet ADR ne s'exécute : Sami fonctionne par règles et lexique appris.

## Questions ouvertes
- Valeurs des seuils (distance sémantique, durée du cache, budgets) : à fixer sur le simulateur.
- Taille du corpus nécessaire à la distillation, et qui relit le darija : Mouna.
- Comptage des tokens propre à chaque fournisseur : à préciser dans chaque adaptateur.
