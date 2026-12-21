# ADR 0019 — Auto-apprentissage de Sami : valider avec le client, corriger la base, LLM en dernier recours

**Statut :** Acceptée par Mouna le 21 déc. 2026 (conception ; le code suit). Détail du flux, des seuils et des tests : [`docs/sami-auto-apprentissage.md`](../sami-auto-apprentissage.md).

## Contexte
Sami (chat de commande, FR-35, FR-37, FR-40) lit les phrases avec une table d'alias écrite à la main (`SamiLexicon`) et un parseur pur (`SamiParser`). Tout mot qu'il ne connaît pas est ignoré en silence. Les clients écrivent de mille façons (fautes, darija en lettres latines, variantes d'écriture) : la table ne sera jamais complète. Mouna veut que Sami s'améliore avec le temps : il vérifie avec le client ce qu'il a compris, corrige sa base d'après la réponse, et n'appelle un LLM qu'en cas de besoin (règle 9 de `CLAUDE.md`, ADR 0015).

## Décision
1. **Le client est l'oracle, pas le LLM.** Sami calcule une confiance par mention, avec des règles déterministes. Au-dessus du seuil « accepter », il propose sans question de plus. Entre « confirmer » et « accepter », il pose une question courte (« J'ai compris du boulgour, c'est bien ça ? »). En dessous de « confirmer », la mention est non résolue.
2. **La réponse du client est un vote, jamais une écriture directe.** Un « oui » ou une correction crée ou renforce une *candidate* dans une table de propositions de lexique. Une candidate n'est utilisée par personne tant qu'elle n'est pas promue. C'est le principe « l'agent propose, le moteur dispose » (ADR 0004) appliqué au lexique.
3. **Promotion déterministe et relue.** Une candidate est promue seulement si une politique en configuration est satisfaite : validation de forme, nombre minimal de clients distincts qui font le même choix, taux d'accord, absence de conflit. En première version, la promotion exige en plus la relecture d'un administrateur (le darija doit être juste). Le mode automatique est un réglage, désactivé par défaut.
4. **Le lexique de base reste dans le code ; le lexique appris s'y superpose.** Un alias appris ne remplace jamais un alias de base. Un alias appris qui désigne deux portions déclenche la question « lequel ? » comme un mot générique.
5. **Tout passe par le journal en ajout seul** (ADR 0002) : phrases interprétées (sans texte libre), réponses aux questions, candidates, promotions, rejets, révocations, appels LLM. Le lexique appris est une projection reconstructible depuis ce journal.
6. **Le LLM est un repli borné et optionnel.** Il n'est appelé que si les règles et le lexique appris laissent une mention non résolue, après le plafond de questions au client, et seulement si un fournisseur est configuré (ADR 0014). Il reçoit le strict nécessaire, rend une sortie structurée validée contre le catalogue, et sa réponse est présentée au client comme n'importe quelle hypothèse : elle ne devient une candidate que si le client confirme. Budget de tokens, cache et plafonds : ADR 0015 et 0005. Chaque phrase inconnue est payée une fois puis apprise.
7. **La version livrée n'a pas besoin de LLM** (ADR 0013) : sans fournisseur (`kind: NONE`), la boucle client → vote → relecture → lexique fonctionne entièrement ; le repli devient « choisis dans la liste » ou « reformule ».

## Calendrier
Mouna a décidé le 21 déc. 2026 que cette fonctionnalité est prioritaire. Elle est donc une exception à la règle de coupe du 28 décembre de `CLAUDE.md` ; le gel du 11 janvier 2027 reste en vigueur et le scénario de simulateur fait partie du périmètre (tranche 4 du document de conception).

## Conséquences
- Le parseur reste une fonction pure : il reçoit le lexique (base + appris, version figée) en argument. Même entrée, même sortie, tests reproductibles.
- Un lexique corrompu ne peut pas fausser une commande : toute proposition reste soumise à « Ajouter à mes boîtes » (FR-35) et à la validation de disponibilité du moteur. Au pire, Sami pose une mauvaise question.
- Nouvelle écriture côté serveur pour Sami (jusqu'ici aucune). Elle se limite à des événements et à la table de propositions de lexique, jamais au stock ni aux commandes (règle 8).
- Vie privée : on ne stocke que des mots isolés ayant passé la validation de forme et leur portion choisie, jamais la phrase entière ni les noms de boîtes.
- Les seuils sont des hypothèses en configuration (règle 4) à valider sur un corpus et sur le simulateur ; aucun chiffre n'est présenté comme mesuré tant qu'il n'a pas été produit (règle 5).
- Coût : une file de relecture à tenir. Sans relecteur, rien n'est promu et Sami se comporte comme aujourd'hui.

## Précisions (Mouna, 21 déc. 2026)
- Relecture admin obligatoire au départ. Seuils en configuration, valeurs de départ à régler avec le simulateur.
- Sami n'apprend que les lettres latines ; les mots en lettres arabes sont délégués au LLM quand un fournisseur est configuré, et ne rejoignent jamais le lexique appris.
- La table de candidates tient lieu de `proposals` du lexique (ADR 0004).
- Conservation 30 jours des candidates, jamais de phrase entière.
- Version livrée : interface de fournisseur et faux adaptateur seulement.
- Questions de Sami : formulations darija existantes uniquement.

## Questions ouvertes
Aucune bloquante. Relecteur : Mouna, dans un écran du backoffice. Voir `docs/sami-auto-apprentissage.md` § 9.
