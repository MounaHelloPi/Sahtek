# Sami : proposition de règles (à valider par Mouna)

Statut : **proposition**, pas encore validée. Référence : SPEC FR-35, FR-37, FR-40, FR-46f ; ADR 0013 (questions ouvertes : « liste exacte des règles fines et gabarits »). Données simulées (règle 6).

Ce document ne décrit que le **chat de commande de Sami**. Le module `recommendation` déjà présent (`AssistantRecommender`) est l'assistant **de cuisine** (décision de lancement d'un lot, mode `ENGINE_ASSISTANT` du simulateur). Ce sont deux choses distinctes, à ne pas confondre (voir « Points à trancher », point 6).

## 1. Principe

- Sami **propose**, le client **confirme**. Rien n'entre dans le plateau avant « Ajouter à mes boîtes ».
- L'interprétation est **déterministe** (mots-clés, nombres, darija, tolérance aux fautes). Aucun LLM (ADR 0013).
- Si Sami ne comprend pas une partie, il **le dit** et ne devine pas en silence.
- Sami ne révèle **jamais** le stock (règle 8). Il ne dit ni « plus que N », ni la quantité disponible exacte.

## 2. Ce que Sami comprend

### 2.1 Portions

Chaque portion a un identifiant (catalogue) et des alias. Les alias sont tirés du nom de la maquette, en minuscules, sans accents.

| Portion (id) | Alias acceptés |
|---|---|
| escalope | « escalope », « escalope grillée » |
| poulet | « poulet mariné » |
| thon | « thon », « thon grillé » |
| saute | « légumes sautés », « saute » |
| vapeur | « légumes vapeur », « vapeur » |
| chak | « chakchouka », « chak » |
| mechouia | « méchouia », « mechouia », « meshouia », « salade méchouia » |
| complet | « pain complet », « complet », « khobz complet » |
| normal | « pain normal », « normal » |
| sans | « pain sans gluten », « sans gluten », « pain sans » |
| riz | « riz » |
| boulgour | « boulgour », « borghoul », « borghol » |
| patate | « potatoes (au paprika fumé) », « pommes de terre », « pomme de terre », « patate(s) », « potates » |
| merguez | « merguez » |
| donut | « chicken donut », « donut » |
| kefta | « kefta » |
| crevettes | « crevettes » |
| oeufs | « œufs », « oeufs », « œufs durs » |
| poisson | « poisson », « poisson blanc » |
| falafel | « falafel » |
| brochpoulet | « brochette de poulet », « brochette poulet » |
| boulettes | « boulettes », « boulettes de dinde » |
| grecque | « salade grecque », « grecque » |
| houmous | « houmous », « houmos » |
| lentilles | « lentilles » |
| harico | « haricots verts », « harico » |
| saltun | « salade tunisienne », « tunisienne » |
| salrouge | « salade rouge », « rouge » |
| omek | « omek houria », « torchi » |
| sallentilles | « salade de lentilles », « salade lentilles » |

**Correspondance floue** : tolérance d'une faute (distance de Levenshtein ≤ 1 pour un mot de 4 à 6 lettres, ≤ 2 au-delà). Pas de correspondance floue sur les mots de 3 lettres ou moins.

**Ambiguïté** : si un mot correspond à plusieurs portions (« salade », « poulet », « pain »), Sami **demande** lesquelles (« Tu veux la salade méchouia, grecque, tunisienne, rouge, de lentilles ou l'omek houria ? »). Il ne choisit pas.

**Hors catalogue** : une portion inconnue n'est jamais ajoutée. Sami répond : « Samahni, je n'ai pas cette portion. Tu peux choisir parmi : … » (liste courte, 3 à 5 noms).

### 2.2 Quantités

- Un nombre écrit devant une portion donne la quantité : « 2 escalope », « deux escalopes ».
- Sans nombre, la quantité est **1**.
- Nombres acceptés : chiffres ; français (un, deux, trois, quatre, cinq, six) ; darija (wahed ou wehed, thnin ou zouz, tletha ou tleta, arb3a, khamsa, setta). Au-delà de 6, Sami demande confirmation.
- « une portion de », « portion de », « de la », « du », « des » sont ignorés.

### 2.3 Boîtes

- Une nouvelle boîte n'est créée **que si le client écrit un nombre de boîtes** : « 2 boîtes », « zouz boîtes », « deux boîtes ». Sinon, Sami ajoute dans la **boîte active** ou dans la boîte **nommée**. (FR-37.)
- « chacune avec… » répartit la liste dans **chaque** boîte créée.
- Exceptions (« sauf une avec du pain complet… ») : **hors périmètre des règles de base**, voir « Points à trancher ». Sami le signale et demande de reformuler par boîte.
- Référence à une boîte : « boîte 2 », « la deuxième boîte », « la dernière », « celle de Sami » (nom donné à la boîte).

### 2.4 Actions de modification (FR-37)

| Phrase type | Action proposée |
|---|---|
| « enlève le pain de la boîte 2 », « enlève une escalope » | retirer 1 portion (dans la boîte citée, sinon la boîte active) |
| « remplace le riz par du boulgour dans la boîte 1 » | retirer riz, ajouter boulgour, dans la boîte 1 |
| « ajoute du riz dans la boîte 2 » | ajouter 1 riz dans la boîte 2 |
| « supprime la boîte 1 » (numéro, rang ou nom) | supprimer la boîte |
| « vide le plateau » | tout vider |

Plusieurs actions dans une même phrase sont acceptées (séparées par « et », « puis », « , »). Une action sur une boîte inexistante est refusée avec un message, sans rien changer.

## 3. Règles de sécurité

1. **Confirmation obligatoire** : toute proposition attend « Ajouter à mes boîtes » ou « Corriger ». Rien n'est appliqué avant.
2. **Disponibilité** : une portion épuisée est proposée comme « bientôt de retour » et **n'est pas ajoutée**. Le serveur revérifie au moment du paiement.
3. **Pas de stock dans les réponses** : voir section 4.
4. **Plafonds** : `sahtek.recommendation.sami.max-boxes: 10` et `max-items-per-sentence: 20` (valeurs validées par Mouna, 20 déc.).
5. **Pas d'écriture serveur** : le parseur est une fonction pure (texte + catalogue → proposition). Il ne touche ni au journal ni au stock. Le plateau reste dans le navigateur jusqu'au paiement (comme aujourd'hui).
6. **Dégradation** : si le service de parsing est indisponible, le chat se ferme avec « Samahni ! Sami revient vite. La vitrine marche sans lui. » (FR-40) ; la vitrine reste utilisable.

## 4. Gabarits de réponse

Ton : humain et chaleureux, français simple, quelques mots de darija (« Ahla », « Behi », « Samahni », « Mrigel », « Saha »). En-tête « Assistant de commande ».

| Situation | Gabarit |
|---|---|
| Accueil | « Ahla bik ! Moi c'est Sami. Dis-moi ce que tu veux comme au comptoir, par exemple « 2 boîtes avec escalope et méchouia ». » |
| Proposition | « Je te propose : Boîte 1 : 1 escalope grillée, 1 salade méchouia. Boîte 2 : … Ajouter à mes boîtes ? » |
| Portion épuisée | « Le riz est bientôt de retour. Je ne l'ajoute pas. » |
| Portion partielle | **À trancher** (voir point 2 ci-dessous). Proposition : « Je n'en ai pas assez pour tout. J'en mets 2 sur 3. » |
| Ambiguïté | « Tu veux quelle salade ? La méchouia, la grecque, la tunisienne, la rouge, celle de lentilles ou l'omek houria ? » |
| Portion inconnue | « Samahni, je n'ai pas cette portion. Tu peux choisir parmi : escalope, poulet mariné, thon grillé… » |
| Pas compris | « Samahni, je n'ai pas bien compris. Dis-moi les portions par leur nom, par exemple « 2 boîtes avec escalope et méchouia ». » |
| Confirmation | « Ajouté à tes boîtes. Tu peux encore changer : « enlève le pain de la boîte 2 ». » |
| Refus de modification | « Je ne trouve pas la boîte 4. Tu en as 2. » |

Aucun gabarit ne contient de nombre de stock, de « plus que N », ni de pourcentage de disponibilité.

## 5. Ce qui est testable

- Table d'alias : chaque alias de la section 2.1 résout vers la bonne portion.
- Fautes courantes (« meshouia », « escalope » sans accent, « boulgour » mal écrit) résolues ; « salade » seule déclenche la question d'ambiguïté.
- Phrase d'exemple de FR-35 : au moins la version simple (« 2 boîtes avec escalope et méchouia ») produit 2 boîtes, 1 escalope + 1 méchouia chacune.
- Boîte nommée et boîte inexistante.
- Aucune réponse ne contient de chiffre de stock (test sur les gabarits).
- Confirmation : aucune modification du plateau avant l'appel de confirmation.
- Simulateur : hors périmètre de cette proposition (le chat n'est pas simulé).

## 6. Points à trancher (Mouna)

1. **Phrase complexe de FR-35** (« sauf une avec du pain complet et l'autre avec du pain sans gluten ») : on la supporte maintenant avec des règles d'exception, ou on demande au client de reformuler boîte par boîte ? *Proposition : reformuler, pour la version livrée.*
2. **Portion partielle** : FR-37 dit « j'en ai mis N », FR-35 dit « signale les partielles ». Or la règle 8 interdit « plus que N ». *Proposition : dire seulement « je n'en ai pas assez pour tout » et proposer le reste retiré, sans chiffre.* Si tu veux le chiffre, il faut modifier la règle 8 : c'est ton choix.
3. **Plafonds** : nombre maximal de boîtes et de portions par phrase. Valeurs à donner.
4. **Table d'alias** : valider la liste ci-dessus (orthographes, darija retenue).
5. **Stockage** : ADR 0004 veut que l'agent n'écrive que dans `proposals`. *Proposition : Sami ne persiste rien (fonction pure, plateau côté navigateur). À confirmer, ou sinon on écrit une ligne `proposals` par proposition confirmée.*
6. **Deux assistants** : ADR 0013 parle d'un seul « assistant » pour la cuisine et le chat. Le code actuel (`AssistantRecommender`, mode simulateur `ENGINE_ASSISTANT`) est l'assistant **de cuisine**. *Proposition : clarifier l'ADR 0013 pour séparer « Sami (chat, client) » et « assistant de lancement (cuisine) ».*

## 7. Prochaines étapes après validation

1. Module `recommendation` : parseur pur `SamiParser` (texte + catalogue → proposition ou questions), avec tests unitaires sur la table d'alias et les gabarits.
2. Endpoint `POST /api/assistant/parse` (sans écriture).
3. Front : panneau de chat (FR-37), vignette active (FR-46f), gabarits, bouton de confirmation.
4. Tests : confirmation obligatoire, aucun stock dans les réponses, dégradation sans Sami.
