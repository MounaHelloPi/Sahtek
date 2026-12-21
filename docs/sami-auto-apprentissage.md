# Sami : conception de l'auto-apprentissage (à valider par Mouna)

Statut : **proposition de conception, aucun code**. Décision : [ADR 0019](adr/0019-sami-auto-apprentissage.md). Références : FR-35, FR-37, FR-40 ; règles 1, 2, 4, 5, 8 et 9 de `CLAUDE.md` ; ADR 0002, 0004, 0005, 0013, 0014, 0015. Données simulées (règle 6).

Les valeurs chiffrées sont des **hypothèses de départ**, en configuration, à valider (marquées « hyp. »). Tout ce qui touche au darija et qui n'existe pas déjà dans le dépôt est marqué **[à valider]** : je n'ai rien inventé.

## 1. Idée en une phrase

Sami lit la phrase avec ses règles ; quand il n'est pas sûr, il **demande au client** ; la réponse du client devient un **vote** sur le lexique ; après répétition et relecture, le vote devient une entrée du lexique ; un **LLM** n'intervient que si tout cela ne suffit pas, et jamais seul.

## 2. Flux

```mermaid
flowchart TD
    A[Phrase du client] --> B[Parseur à règles<br/>lexique de base + lexique appris]
    B --> C{Confiance<br/>par mention}
    C -->|≥ accepter| P[Proposition<br/>Ajouter à mes boîtes]
    C -->|entre confirmer et accepter| Q[Question courte au client<br/>J'ai compris X, c'est bien ça ?]
    C -->|< confirmer| U[Mention non résolue]
    Q -->|Oui| V1[Vote + : mot → portion]
    Q -->|Non, c'est Y| V2[Vote − sur X, vote + sur Y]
    Q -->|Aucune de ces portions| U
    V1 --> P
    V2 --> P
    U --> L{Fournisseur configuré,<br/>budget et plafonds OK,<br/>pas en cache ?}
    L -->|oui| M[Appel LLM borné<br/>sortie structurée validée<br/>contre le catalogue]
    L -->|non| R[Reformule ou<br/>choisis dans la liste]
    M --> Q
    V1 --> J[(Journal en ajout seul)]
    V2 --> J
    M --> J
    J --> K[Candidates de lexique]
    K --> G{Politique de promotion<br/>validation de forme,<br/>clients distincts, accord,<br/>sans conflit}
    G -->|remplie| H[Relecture admin]
    H -->|acceptée| N[Entrée active du lexique appris<br/>version +1]
    H -->|refusée| X[Rejetée, jamais re-proposée]
    N --> B
```

Rien n'entre dans le plateau sans « Ajouter à mes boîtes » : l'apprentissage ne change pas cette règle (FR-35).

## 3. Confiance et seuils

Score par mention, calculé sans LLM :

| Cas | Score de départ (hyp.) |
|---|---|
| Nom du catalogue ou alias de base, mot entier | 1,00 |
| Alias appris et promu | 0,90 |
| Faute à distance 1 d'un alias (règle de la proposition de règles § 2.1) | 0,80 |
| Faute à distance 2 (mots longs seulement) | 0,60 |
| Mot générique (« salade », « pain »…) | question « lequel ? » déjà en place, hors score |
| Mot inconnu en position de portion | 0 : non résolu |

Seuils en configuration, sous `sahtek.recommendation.sami.learning` :

- `accept-threshold` (hyp. 0,85) : au-dessus, pas de question.
- `confirm-threshold` (hyp. 0,55) : entre les deux, question ; en dessous, non résolu.
- `max-questions-per-sentence` (hyp. 2) : au-delà, Sami garde les deux plus incertaines et demande de reformuler le reste. Évite de fatiguer le client.
- `max-candidates-offered` (hyp. 4) : portions proposées dans une question, classées par distance, jamais une portion épuisée présentée comme disponible.

Détail à fixer à l'implémentation : aujourd'hui les mots non reconnus sont ignorés en silence. Il faut les classer (quantité, verbe, mot vide, mot de boîte, **mot en position de portion** après « avec », « et », « de » ou une quantité). Seuls ces derniers sont candidats ; c'est la source de faux positifs à tester en priorité.

### Les questions au client

Boutons d'au moins 44 px, libellés explicites, pas de couleur seule (règle 7 transposée au front). Exemples en français simple (gabarits à ajouter à ceux de `sami-regles-proposition.md` § 4) :

- « J'ai compris 2 boîtes avec escalope grillée et salade méchouia. C'est bien ça ? » → [Oui, c'est ça] [Corriger] (le bouton « Corriger » existe déjà).
- Mot incertain : « « boulgur » : tu veux dire le boulgour ? » → [Oui] [Non, une autre portion] [Aucune de ces portions].

Pas de nouvelle expression en darija dans ces gabarits sans ton accord **[à valider]** ; je réutilise seulement celles déjà dans FR-40 (Ahla, Behi, Samahni, Saha, Mrigel, Ma famma hatta mochkla). Les questions ne disent jamais un stock (règle 8).

## 4. Corriger la base : où et comment

### 4.1 Deux couches
1. **Lexique de base** : `SamiLexicon` dans le code, inchangé.
2. **Lexique appris** : table PostgreSQL, lue au démarrage et à chaque promotion, passée au parseur comme argument (version figée par requête).

### 4.2 Tables (module `recommendation`, aucun accès par un autre module)
- `sami_lexicon_candidates` (propositions, mutable) : mot normalisé, portion visée, écriture (latine ou arabe), votes pour, votes contre, nombre de clients distincts, premier et dernier vu, statut `CANDIDATE | READY_FOR_REVIEW | REJECTED`.
- `sami_lexicon_entries` (projection du lexique actif) : mot, portion, version d'apparition, relecteur, date, statut `ACTIVE | REVOKED`.
- La **source de vérité** est le journal `events` (ADR 0002, JSON versionné). Les deux tables se reconstruisent depuis lui.

### 4.3 Événements ajoutés au journal (version 1 de chacun)
`SamiPhraseInterpreted` (niveau de confiance, nombre de mentions résolues / à confirmer / non résolues, source RULES, LEARNED ou LLM, version du lexique ; **pas** le texte de la phrase) · `SamiQuestionAnswered` (mot, portion proposée, réponse OUI / NON / AUTRE / AUCUNE, portion choisie) · `LexiconCandidateRecorded` · `LexiconEntryPromoted` · `LexiconEntryRejected` · `LexiconEntryRevoked` · `SamiLlmCalled` (tokens en entrée et sortie, coup de cache, issue). Horodatage par `Clock` injectée (règle 3). Aucune donnée de stock.

### 4.4 Ce que Sami apprend, et ce qu'il n'apprend jamais
- Appris : un **mot ou une courte suite de mots** (3 mots max, hyp.) → **une portion du catalogue**.
- Jamais appris : nombres, quantités, verbes de modification, mots de boîte, noms de boîtes, disponibilité, tout ce qui ressemble à un stock, toute phrase entière.

## 5. Empêcher un client de corrompre la base

Principe : **un client ne peut influencer le lexique que par un vote, et un vote seul ne change rien.**

1. **Validation de forme** avant même de créer une candidate : longueur (2 à 24 caractères, hyp.), lettres latines ou arabes seulement, ni chiffre ni ponctuation, ni mot réservé (nombres, verbes, mots de boîte, mots vides), portion cible existante dans le catalogue.
2. **Un vote par client et par couple (mot, portion).** « Client » = identifiant de session anonyme, haché, sans donnée personnelle.
3. **Seuil de répétition** pour devenir *prête à relire* : au moins `min-distinct-clients` clients distincts (hyp. 5), taux d'accord ≥ `min-agreement` (hyp. 0,8), sur une durée minimale (hyp. 2 jours) pour éviter un pic de spam d'une minute.
4. **Conflit** : si un deuxième couple pour le même mot dépasse `conflict-share` (hyp. 0,25), la candidate est bloquée : à la relecture, l'admin choisit « une seule portion », « mot ambigu : demander lequel » ou « rejeter ».
5. **Relecture admin obligatoire en première version** (réglage `promotion.mode: REVIEW`). Modes futurs, désactivés par défaut : `AUTO_TYPOS` (fautes à distance 1 d'un alias de base, seulement) et `AUTO`.
6. **Révocation** : un administrateur peut révoquer une entrée ; c'est un événement, la projection se met à jour, l'historique reste.
7. **Limite des dégâts** : même une entrée fausse ne fait qu'orienter une question ; la proposition reste confirmée par le client et validée par le moteur.
8. **Limite de débit** : nombre de votes par session et par minute plafonné (hyp. à fixer avec le plafond de messages du chat).
9. **Rétention** : candidates non promues effacées de la projection après `candidate-ttl` (hyp. 30 jours) ; les événements du journal, eux, ne contiennent déjà aucun texte libre.

### Relecture
Un écran simple dans le backoffice (même exigences de design que l'écran cuisine, `SPEC.md` § 6b) : liste « à relire » avec mot, portion proposée, nombre de clients, taux d'accord, boutons **Accepter / Refuser / Mot ambigu**, chacun avec libellé. Hors du chemin de la cuisine : aucune action de relecture n'est exigée en plein rush.

## 6. Appel LLM : quand, comment, à quel coût

**Quand** (toutes les conditions) :
1. il reste au moins une mention non résolue après règles, lexique appris et questions au client ;
2. un fournisseur est configuré (`provider.kind` ≠ `NONE`) ; sinon repli « reformule / choisis dans la liste » ;
3. le plafond quotidien (`provider.daily-call-cap`) et un plafond par session (hyp. 2) ne sont pas atteints, et le coupe-circuit (ADR 0005) est fermé ;
4. la mention non résolue n'est pas déjà en cache.

**Comment** : via `ProviderClient` (ADR 0014), sans type propre à un fournisseur hors de son adaptateur. Entrée minimale : les mots non résolus et la liste id + nom du catalogue, **sans stock, sans le reste de la phrase, sans donnée personnelle**. Sortie structurée courte : pour chaque mot, une portion du catalogue ou « aucune », avec une confiance. La sortie est **validée contre le catalogue** (une portion inconnue est rejetée). Budgets d'entrée et de sortie : `provider.max-input-tokens` et `max-output-tokens` déjà en configuration. Raisonnement approfondi désactivé (ADR 0015).

**Pourquoi c'est borné** : cache par mot normalisé (une phrase inconnue n'est payée qu'une fois) ; plafonds par jour et par session ; une réponse de LLM n'a pas plus d'autorité qu'un mot flou : elle repasse par la question au client. À terme, un mot appris n'appelle plus jamais le LLM : **le coût décroît avec l'usage**.

**Neutralité** : aucun fournisseur n'est préféré ; le choix se fera sur critères de succès explicites (ADR 0013 et 0014). La version livrée n'implémente que l'interface et un faux adaptateur déterministe de test.

## 7. Ce qui est testable

Chaque ligne = test automatisé, sans réseau ni LLM réel.

| Sujet | Test |
|---|---|
| Parseur pur | même entrée + même version de lexique → même sortie ; le lexique appris est un argument |
| Scores | table de cas : alias exact, appris, faute à distance 1 et 2, mot générique → bon niveau (accepter / confirmer / non résolu) pour les seuils de la config |
| Seuils | changer la config change le comportement, sans recompiler (règle 4) |
| Questions | jamais plus de `max-questions-per-sentence` ; aucune ne contient un stock ; une portion épuisée est « bientôt de retour » |
| Votes | « oui » → vote +, « non, c'est Y » → vote − et vote + ; un client ne vote qu'une fois par couple |
| Validation de forme | mots à chiffres, trop longs, mots réservés, noms de boîtes, phrase entière → aucune candidate |
| Promotion | table pilotée par `Clock` injectée : sous les seuils → rien ; seuils atteints mais durée trop courte → rien ; conflit → bloquée ; tout OK → prête à relire |
| Attaque | un seul client qui répète 1000 fois → une seule voix ; N faux clients très rapides → bloqué par la durée minimale |
| Relecture | seule une entrée acceptée change le lexique actif ; un refus n'est jamais re-proposé ; une révocation retire l'entrée |
| Journal | pas de texte libre dans les événements ; reconstruction du lexique depuis le journal = projection courante |
| Isolement | test d'architecture : seul `recommendation` importe un client de fournisseur ; aucun accès aux tables d'un autre module (règle 1) |
| LLM | avec un faux adaptateur : appelé seulement si les conditions du § 6 sont réunies ; zéro appel si `NONE`, si cache, si plafond atteint ; sortie hors catalogue rejetée ; dépassement du budget d'entrée = échec |
| Dégradation | fournisseur en panne ou plafond atteint → Sami garde le repli « choisis dans la liste », la vitrine fonctionne (FR-40) |
| Simulateur | nouveau scénario de chat, graine et config rapportées : corpus synthétique de variantes (fautes, variantes d'écriture) joué avant et après apprentissage ; on mesure la part de phrases résolues sans question, sans LLM, le nombre de questions par phrase, et les tokens par commande (zéro sans fournisseur). **Aucun chiffre n'est annoncé avant d'avoir été produit.** |

## 8. Plan par tranches (si validé)

Priorité : haute (décision de Mouna, 21 déc. 2026). Les tranches 1 à 3 sont à finir avant le gel du 11 janvier ; la tranche 4 doit livrer le scénario de simulateur avant, pour que les chiffres existent à la livraison du 15 janvier 2027. Le choix 4 (écriture côté serveur) et le choix 1 (relecture) conditionnent la tranche 2 et sont à trancher en premier.

1. Classification des mots inconnus + score de confiance, sans stockage ; questions et boutons côté chat.
2. Journal : événements de vote, table de candidates, validation de forme, politique de promotion.
3. Lexique appris en lecture seule dans le parseur + écran de relecture.
4. Interface de fournisseur pour Sami + faux adaptateur + cache + plafonds ; scénario de simulateur.

## 9. Choix qui reviennent à Mouna

1. **Relecture obligatoire ou promotion automatique ?** Ma recommandation : relecture obligatoire pour tout au départ, parce que le darija doit être juste. Alternative : `AUTO_TYPOS` pour les seules fautes à distance 1 d'un alias de base.
2. **Qui relit le darija et l'arabe ?** Il faut un relecteur qui lit les deux écritures. Sami doit-il aussi apprendre l'écriture arabe (le chat la comprend déjà, FR-40) ou seulement les lettres latines **[à valider]** ?
3. **Seuils de départ** (§ 3 et § 5) : les valeurs marquées « hyp. » te conviennent-elles comme point de départ, à ajuster sur le simulateur ?
4. **Écriture côté serveur par Sami** : l'ADR 0004 dit que l'agent n'écrit que dans `proposals`. Je propose que `sami_lexicon_candidates` soit ce « `proposals` du lexique » et que seule la promotion (déterministe + admin) écrive le lexique actif. À confirmer, ou sinon une ligne dans `proposals` par vote.
5. **Vie privée et durée de conservation** : OK pour ne garder que des mots isolés validés et un identifiant de session haché, avec 30 jours de rétention des candidates ?
6. **LLM dans cette version** : interface et faux adaptateur seulement (cohérent avec l'ADR 0013, ma recommandation), ou aussi un adaptateur réel ? Dans ce cas, le choix du fournisseur suit les critères de succès, pas d'office l'API Claude.
7. ~~Calendrier~~ **Tranché par Mouna le 21 déc. 2026 : cette fonctionnalité est prioritaire.** Elle passe donc devant la règle de coupe de `CLAUDE.md` (« sans chiffres du simulateur au 28 décembre, rien d'autre ne commence ») : c'est une exception décidée, pas un oubli. Le gel des fonctionnalités du 11 janvier reste en vigueur, et la tranche 4 (scénario de simulateur) sert aussi à produire les chiffres. À toi de dire si `CLAUDE.md` doit citer cette exception.
8. **Formulations de Sami en darija** dans les questions : je n'ai ajouté aucune expression nouvelle ; si tu en veux, donne-les ou valide mes propositions.

## 10. Exigences proposées pour `SPEC.md` (après validation)
- FR-47 Questions de confirmation de Sami selon la confiance (§ 3).
- FR-48 Lexique appris, votes, promotion et relecture (§ 4 et 5).
- FR-49 Repli LLM borné et optionnel pour les mots non résolus (§ 6).
