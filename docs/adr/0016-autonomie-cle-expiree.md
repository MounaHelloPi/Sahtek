# ADR 0016 — Autonomie si une clé de fournisseur est expirée ou refusée

**Statut :** Proposée

## Contexte
Une clé d'accès peut expirer, être révoquée ou refusée. Le restaurant doit continuer à fonctionner (NFR-1). L'ADR 0005 prévoit déjà coupe-circuit et repli, mais ne traite pas ce cas précis. Aucun fournisseur n'est favorisé.

## Décision
Ce cas complète l'ADR 0005 ; il passe par l'interface de l'ADR 0014.
- **Détection :** l'interface de fournisseur rend une erreur typée distincte « authentification refusée ou expirée », que chaque adaptateur traduit depuis ses propres erreurs.
- **Bascule :** cette erreur ouvre le coupe-circuit immédiatement, sans attendre N échecs, et `RulesRecommender` prend le relais avec le mode manuel et son bandeau (FR-19, FR-20).
- **Rien de bloqué :** cuisine et caisse n'appellent jamais le fournisseur dans leur chemin critique ; l'appel est asynchrone et ses échecs n'atteignent pas ces écrans.
- **Signalement :** une alerte à l'exploitant (journal et bandeau d'administration) indique le fournisseur et la cause, jamais la valeur de la clé ni un fragment (NFR-6).
- **Reprise :** après remplacement de la clé en configuration, une sonde périodique à faible coût referme le coupe-circuit sans redémarrage.

## Conséquences
- Une clé refusée ne consomme pas le plafond d'appels (ADR 0005) ni de tokens (ADR 0015).
- Le chat de Sami disparaît avec un message clair (FR-35) pendant la panne, puis revient seul.

## Critère de vérification
Un test de simulateur utilise un adaptateur dont la clé est refusée en cours de rush : aucune commande ni lancement n'est bloqué, `RulesRecommender` répond, le bandeau « Mode manuel » apparaît, l'alerte ne contient pas la clé. Quand l'adaptateur accepte de nouveau, l'assistant reprend sans redémarrage.

## Questions ouvertes
- Fréquence de la sonde de reprise et canal d'alerte de l'exploitant : à définir (SPEC § 7).
