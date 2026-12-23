# SPEC — resto-healthy

## 1. Contexte et objectif

Projet portfolio. Un resto healthy en ligne : le client compose son repas portion par portion et ne paie que ce qu'il mange. Un moteur de pilotage prépare la cuisine au rush du midi ; un assistant optionnel à règles avancées affine les décisions ; un LLM pourra être branché plus tard derrière la même interface (ADR 0013).

Objectifs de démonstration :
- architecture événementielle propre et testée ;
- cœur déterministe + assistant optionnel à règles avancées, sans LLM dans la version livrée (LLM encadré possible plus tard, dégradation propre sans lui) ;
- déterministe d'abord : un LLM n'intervient que lorsque c'est pertinent, et l'optimisation des tokens est le but technique du backend (NFR-8) ;
- évaluation chiffrée sur simulateur : baseline vs moteur vs moteur + assistant ;
- interface immersive (scène illustrée à zones cliquables).

Toutes les données sont simulées. Ce n'est pas un outil de sécurité alimentaire.

## 2. Périmètre

**Dans le périmètre :** catalogue de portions, commande, stock, moteur de prévision de rupture, alertes cuisine, mode manuel (formulaires), assistant optionnel, simulateur, interfaces client et cuisine, déploiement.

**Hors périmètre :** intégrations réelles avec les apps de livraison, gestion d'emballage, c'est-à-dire design et stock (la facturation de l'emballage, par boîte, reste dans le périmètre : FR-32, FR-34), commissions, caisse physique, paiement réel.

## 3. Acteurs

- **Client (bureau)** : compose et commande avant l'heure limite.
- **Chef / cuisine** : reçoit les alertes, confirme les lots (rôle « Cuisine »).
- **Opérateur** : règle les paramètres, utilise le mode manuel (rôle « Opérateur »).
- **Administrateur** : tout ce que fait l'opérateur, plus la politique du moteur, les comptes et rôles, et la relecture des mots appris par Sami (rôle « Admin », ADR 0019, codée).

## 4. Modèle de prix

Prix **par portion**, affiché à côté de chaque portion, par catégorie : protéine, légume (cuit/vapeur/sauté), salade, sauce, pain (complet/sans gluten). Le client compose librement ; le prix total est la somme des portions. Le coût réel d'une portion est calculé séparément (marge par portion).

## 5. Exigences fonctionnelles

**Client**
- FR-1 Scène de resto panoramique illustrée, ambiance inspirée d'un café tunisien, avec trois zones : Entrée, Vitrine, Caisse.
  - FR-1a Sélecteur de zone (pastille segmentée) et libellé « Tu regardes : … » ; la caméra glisse (translation CSS) d'une zone à l'autre ; flèches de bord en complément. Sous 600 px (portrait), le sélecteur et les flèches deviennent trois onglets en bas (Entrée, Vitrine, Caisse, avec libellé écrit ; la caisse porte le nombre de portions), plus un balayage horizontal de l'écran (≥ 60 px, hors rangées défilantes) ; la caméra glisse de la même façon.
  - FR-1b Hotspots placés en coordonnées relatives sur l'image : pastilles libellées (« La vitrine · compose ton plateau », « Caisse · paie »). Sous 600 px, les onglets du bas remplacent ces pastilles ; l'entrée garde la porte et un bouton « Entrer · compose ton plateau ».
  - FR-1c Dans la vitrine, les portions sont des cartes cliquables avec prix ; une portion épuisée est grisée en direct.
  - FR-1d Bandeau d'activité en haut (flux SSE) : stock bas, portion épuisée, lot prêt.
  - FR-1e Mascotte = point d'entrée de l'assistant (bulle d'invite) ; si l'assistant est indisponible, elle propose le formulaire à la place.
  - FR-1f Hotspots accessibles au clavier, avec libellé et cible tactile suffisante ; ambiance sonore optionnelle, coupée par défaut. Effets sonores : bruit de talons (FR-38) et effet « Cash Register » pour la caisse ; sources et licences dans `design/CREDITS.md`, les fichiers bruts ne sont pas versionnés.
- FR-2 Choisir des portions dans la vitrine (vue rapprochée 2D cliquable, prix visible).
- FR-3 Voir le stock en direct : portion épuisée = grisée ou retirée.
- FR-4 (retiré) : pas de raccourci « Commande rapide ». La commande passe par l'assistant Sami (FR-35, FR-37).
- FR-5 Passer commande avant l'heure limite pour un créneau de livraison.

**Moteur**
- FR-6 Suivre le stock total par composant = vitrine + réserve + en cuisson.
- FR-7 Calculer le temps avant rupture : `restant / rythme` (rythme = moyenne glissante des ventes/précommandes).
- FR-8 Déclencher une alerte quand `temps avant rupture ≤ délai de production + marge` et qu'aucun lot en cours ne couvre le besoin. Politique par défaut « rythme » (ADR 0017 : simple et stable). Variante optionnelle « profil horaire + tendance » : alerte quand le stock prévu à l'arrivée d'un lot, avec demande = `(v + pente × T/2) × T`, passe sous le stock minimum du plat, avec zone neutre.
- FR-9 Proposer une taille de lot : `ceil(rythme × horizon)`, arrondie à la capacité du grill, plafonnée. Variante « profil + tendance » : le manque prévu, arrondi à un palier configuré entre un lot min et un lot max. Politique choisie par `sahtek.engine.policy` ; tous les paramètres sont en configuration (ADR 0012).
- FR-10 Suivre l'âge de chaque bac ; retrait à la durée max de qualité (configurable par composant).
- FR-11 Fermer automatiquement un composant épuisé dans la vitrine.

**Cuisine**
- FR-12 Écran avec alertes actionnables (« Escalope : lancer 12 portions, rupture dans ~7 min »).
- FR-13 Confirmation « lancé » puis « prêt » ; le stock se met à jour ; pas de 2ᵉ alerte pour un lot en cours.
- FR-14 Alerte non confirmée : répétition puis escalade après X minutes.
- FR-15 Bouton « retiré / jeté » pour corriger le stock.

**Assistant optionnel et repli**
- FR-16 Interface unique `Recommender` (règles ou assistant) ; les écrans ne changent pas.
- FR-17 L'assistant (à règles avancées, sans LLM dans la version livrée, ADR 0013) propose : ajustement de prévision (jour, pic), taille de lot, explication. Il n'a aucun accès en écriture direct.
- FR-18 Le moteur valide chaque proposition par des garde-fous.
- FR-19 Coupe-circuit + plafond quotidien d'appels, applicables seulement si un fournisseur externe (LLM) est branché plus tard (ADR 0013) ; bascule automatique en mode manuel, avec bandeau visible. Sans fournisseur externe, il n'y a ni appel à plafonner ni circuit à couper : le mode manuel reste disponible.
- FR-20 Mode manuel, dans l'écran cuisine « le passe » (maquette B validée par Mouna le 23 déc. 2026, https://claude.ai/artifact/Y2yiFy1oX7rr7EB9646hha). Trois colonnes À lancer / En cuisson / En vitrine (une à la fois sous 720 px, avec compteurs). Un Opérateur ou un Administrateur bascule entre « Mode manuel » et « Assistant à règles » d'une touche, sans fenêtre ; qui et quand vont au journal. En manuel : la taille du lot est modifiable (de 1 à la capacité du lot), un écart avec la proposition du moteur est noté au journal ; le « rythme attendu » (×0,7 à ×2, pour 30 min, 1 h ou 2 h puis retour automatique à ×1, bornes en configuration) est réservé aux Opérateurs. En assistant : un seul bouton « Lancer N portions » (proposition du moteur, contrôlée par le moteur). Tant que `AgentRecommender` n'existe pas (tranche 5), le mode assistant se limite à ce bouton unique. Imprévus : « Autre… » sur chaque portion, **à tout moment** (pas seulement en mode manuel) : retirer (tous les rôles), substituer ou fermer en vitrine (Opérateur et Administrateur ; le client voit seulement « Bientôt de retour », jamais de chiffre). Les commandes à préparer (FR-43) vivent dans un quatrième onglet « Commandes » avec compteur, à côté de Cuisine, Paramétrage et Journal (validé par Mouna le 23 déc.). Tout geste de cuisine s'annule pendant 8 s par un événement compensatoire (lot annulé, retrait restauré, portion rouverte, mode et rythme rétablis ; « Prête » seulement si les portions ne sont pas déjà vendues). Une raison facultative peut être ajoutée en une touche après le geste (Rush, Assistant peu fiable, Test, Autre) ; jamais obligatoire.

**Simulateur**
- FR-21 Générateur de commandes reproductible (graine), horloge accélérée.
- FR-22 Trois modes comparés : baseline naïve (alerte à N restantes), moteur seul (avec `RulesRecommender`, repli simple sur les chiffres), moteur + assistant à règles (règles plus fines, avec explication de chaque suggestion en langage clair, ADR 0013).
- FR-23 Rapport de métriques exportable.

**Confidentialité du stock**
- FR-24 L'interface client n'affiche aucun chiffre de stock ; une portion indisponible affiche « Bientôt de retour ». L'API publique n'expose pas les quantités.
- FR-25 Chaque portion affiche sa quantité, en grammes ou en nombre de pièces (ex. « 200 g », « 3 pièces »), sur la carte de la vitrine, dans le plateau et sur le ticket. Modèle : `unit` (g ou pièces) + `quantity` par portion, valeurs dans la configuration, jamais en dur. Ne pas confondre avec le stock (FR-24), qui reste invisible au client.
- FR-26 Portions adaptées à un mode de vie sain et à un régime riche en protéines : portions protéinées de 120 à 150 g cuits (environ 30 à 40 g de protéines), légumes à 150 g, féculents à 150 g cuits. Seules les cartes de la catégorie Protéines affichent, dans la vitrine uniquement, une estimation de protéines (« ≈ 37 g »), le plateau de la vitrine affiche le total, et la mention « Quantités, protéines et IG indicatifs » est visible. Ces chiffres ne sont pas repris à la caisse (aucune utilité pour payer). Valeurs en configuration, issues d une table de composition (type USDA) et à valider par un nutritionniste avant tout usage réel ; aucun conseil médical ni objectif personnalisé.
- FR-27 Féculents : riz et boulgour (150 g cuits) en plus du quinoa et des pains. Seules les cartes des catégories Féculents et Pains affichent un indice glycémique approximatif avec son niveau en toutes lettres (bas ≤ 55, moyen 56–69, élevé ≥ 70) ; les autres catégories n affichent aucun IG, pour garder la vitrine lisible. Valeurs approximatives en configuration, variables selon la variété et la cuisson, à valider par un nutritionniste ; aucun conseil médical.
- FR-28 La vitrine reste sobre : le libellé de catégorie n apparaît sur les cartes que dans les onglets « Les plus vendus » et « Tout » ; les onglets de filtre sont discrets (texte atténué, l onglet actif en fond clair et liseré). La vitrine passe à l échelle : catalogue piloté par la configuration (aucune portion en dur dans l UI), filtre par catégorie (onglets avec compteur, cibles 44 px), grille qui défile à l intérieur d un panneau de hauteur fixe, sans changer la mise en page. Même principe côté cuisine (liste des bacs défilante). Objectif : 12 portions aujourd hui, 40 sans refonte ; à mesurer avec le simulateur.
- FR-29 À la caisse, le client modifie sa commande : une portion de moins ou de plus (désactivé si indisponible) et « Retirer » pour supprimer une ligne ; totaux et emballage se recalculent ; plateau vide = retour à la vitrine. Cibles 44 px.
- FR-30 Accueil de la vitrine = les 12 portions les plus vendues (classement calculé sur les ventes, jamais saisi à la main), avec onglets « Tout » et une catégorie par type ; une catégorie peut dépasser 12 portions (les protéines en ont 16 dans la maquette) et défile à l intérieur du panneau. Données de ventes de la maquette : simulées.
- FR-31 Le plateau est une file de boîtes. Le client prend une boîte vide sur la pile (FR-46) (sous 600 px : « + Nouvelle boîte » du plateau du bas, FR-46g), puis remplit la boîte active en cliquant sur « + Ajouter » ou en glissant-déposant une portion de la vitrine sur la boîte de son choix. Chaque boîte peut recevoir un nom (ex. un collègue). Contenu modifiable à tout moment dans le gros plan de la boîte (FR-46 : − / +, retirer, déplacer vers une autre boîte, vider) ou par le × de la boîte (supprimer : les portions retournent en vitrine), avec « Annuler ». Une boîte vide est supprimée automatiquement au passage en caisse.
- FR-32 Emballage facturé par boîte remplie, pas par commande : chaque boîte porte son propre coût d emballage (boîte + sac individuel ; exemple 0,60 DT, en configuration). La caisse affiche une ligne « Emballage de la boîte » dans chaque boîte, sans ligne d emballage globale, pour que chaque personne sache exactement combien payer. Total général = somme des boîtes (portions + emballage). Les boîtes vides ne sont pas facturées. Stock d emballages côté cuisine : hors de ce stade.
- FR-32b Plafond de la caisse : 20 boîtes au maximum par commande et 10 éléments (somme des quantités) au maximum par boîte, par défaut ; réglables dans le paramétrage cuisine (ADR 0021). Au-delà, la commande est refusée (400) avec une phrase qui ne parle jamais du stock. Lecture de Mouna du 23 déc. à confirmer : plafonds par boîte et par commande, pas par plat.
- FR-34 Sous-total par boîte, emballage de la boîte compris : affiché par défaut dès qu il y a plus d une boîte à la caisse (le client peut le masquer). La somme des sous-totaux égale le total général, ce qui permet à des collègues de se répartir l addition au centime près.
- FR-35 Commande en texte libre (assistant optionnel) : à la place des suggestions automatiques, le client ouvre le chat de Sami (FR-40) et décrit sa commande (ex. « 2 boîtes, chacune avec 1 portion d escalope grillée et de la salade méchouia, sauf une avec du pain complet et l autre avec du pain sans gluten »). L assistant répond par une proposition lisible, boîte par boîte, avec quantités ; rien n est ajouté avant la confirmation du client (« Ajouter à mes boîtes » ou « Corriger »). Il tolère les fautes de frappe, ne propose que des portions disponibles et signale celles qui sont épuisées (« bientôt de retour ») ou partielles, sans jamais révéler le stock. Les boîtes créées s ajoutent au plateau et restent modifiables. Si l assistant est indisponible (avec les règles livrées, cas rare ; avec un fournisseur externe branché plus tard : clé expirée, refusée ou épuisée, ADR 0016), le chat disparaît avec un message clair et la vitrine fonctionne seule. L interprétation est faite par des règles (mots-clés, nombres, darija, tolérance aux fautes), sans LLM dans la version livrée (ADR 0013) ; elle propose et le moteur valide (même principe que FR-17 et FR-18). Un LLM pourra remplacer ces règles plus tard derrière la même interface.
- FR-36 Tapis roulant : le plateau de la vitrine est un tapis roulant sur lequel sont posées les boîtes. Quand le client ajoute une portion avec « + Ajouter », l'icône de la portion part de sa carte dans la vitrine et vole jusqu'à la boîte active, qui réagit à l'arrivée (le glisser-déposer n'a pas besoin de cette animation). Le tapis reste immobile pendant le choix : il ne tourne qu'au clic sur « Aller à la caisse », les boîtes partent alors vers la caisse, puis l'écran de caisse s'affiche. Animations désactivées si le système demande de réduire les animations.
- FR-37 Chat en panneau latéral et modifications : le chat n'existe que dans la vitrine et est fermé au départ. Sous 600 px, le panneau devient une feuille du bas de 86 % de la hauteur, par-dessus la vitrine (qui ne se décale pas) : saisie de 3 lignes, mêmes règles, fermeture par « Fermer », un clic à côté ou Échap, et le chat se ferme quand on quitte la vitrine. Sur grand écran, un clic sur la vignette de Sami (FR-46) ouvre un panneau à gauche ; la vitrine, la pile de boîtes, le tapis et le total se décalent à droite (vitrine en 5 colonnes au lieu de 6) et restent entièrement visibles ; la zone de saisie est grande (≈ 6 lignes) ; changer de zone ferme le chat. À la confirmation, chaque portion vole de sa carte dans la vitrine vers sa boîte sur le tapis (depuis le panneau si la carte n'est pas visible) ; les portions retirées repartent vers la vitrine. Modifications par texte : retirer (« enlève le pain de la boîte 2 », « enlève une escalope »), remplacer (« remplace le riz par du boulgour dans la boîte 1 »), ajouter (« ajoute du riz dans la boîte 2 »), supprimer une boîte (numéro, rang ou nom) ou tout vider (« vide le plateau ») ; plusieurs actions par phrase. Une nouvelle boîte n'est créée que si le client écrit un nombre de boîtes (« 1 boîte avec… », « zouz boîtes ») ; sinon le chat ajoute dans la boîte active ou dans la boîte nommée. Toute proposition est appliquée seulement après confirmation du client.
- FR-38 Entrée : le lien de la maquette s'ouvre toujours sur l'entrée. Un seul chemin évident vers la vitrine. Flèche plate, semi-transparente et cliquable au sol devant la porte, avec l'étiquette « Entrer · compose ton plateau ↑ » ; la porte est aussi cliquable ; au clavier, Tab puis Entrée sur la flèche. Ardoise de bienvenue avec la promesse (« Ici, tu paies ce que tu manges · Portions au choix · Prix affichés »). Passage entrée → vitrine : la caméra avance vers la porte d'un mouvement fluide, sans secousses (zoom, 1,9 s), avec 4 bruits de talons (extrait d'un enregistrement Pixabay de dragon-studio, Pixabay Content License ; source et conditions dans `design/CREDITS.md`), puis la vitrine apparaît en fondu. Les autres trajets restent des glissements. Animations et son coupés si le système demande de réduire les animations.
- FR-39 Vitrine fluide : recherche par nom, catégorie ou ingrédient à droite des onglets (message si aucun résultat, un onglet vide la recherche) ; les 8 onglets tiennent sur une ligne ; fondu « ↓ Fais défiler · N portions » quand la grille dépasse deux rangées ; pastille « ×n » sur chaque carte déjà dans le plateau ; survol d'une carte : la composition s'affiche sans cacher « + Ajouter » ; « Aller à la caisse » reste désactivé quand le plateau est vide, sans texte d'explication (retiré à la demande de Mouna, 20 déc.) ; la flèche droite n'apparaît que si le plateau n'est pas vide et fait tourner le tapis ; mention « indicatif » (ⓘ) pour protéines et IG.
- FR-40 Personnage du chat : Sami, caissier tunisien. Ton humain et chaleureux, en français simple avec quelques mots de darija (Ahla, Behi, Samahni, Mrigel, Saha, Ma famma hatta mochkla). Indicateur « Sami écrit… » avant chaque réponse (0,7 à 1,6 s). L'en-tête indique « Assistant de commande » : le client ne doit pas croire qu'il parle à une vraie personne. Le chat comprend les nombres et quelques mots en darija, **en lettres latines seulement** (wahed, zouz, tletha, arb3a, khamsa, setta, khobz, slata, mrigel…). Décision de Mouna, 23 déc. 2026 : pas de lettres arabes pour le moment ; la lecture de l'arabe est reportée après la livraison (elle demanderait un LLM, absent de la version livrée, ADR 0013 et 0019). Orthographe « Mrigel » confirmée. Il ne révèle jamais le stock : une portion épuisée est « bientôt de retour », une quantité partielle est annoncée comme « je n'en ai pas assez pour tout, j'en ai mis N ». Si l'assistant est indisponible, la vignette passe en gris, non cliquable, un message l'indique (« Samahni ! Sami revient vite. La vitrine marche sans lui. ») et la vitrine fonctionne seule.
- FR-41 Frais de livraison : montant par défaut configurable (4,00 DT, réglage « livraison »), compté une fois par commande dès que le plateau n'est pas vide et inclus dans le total de la vitrine (« Total, emballage et livraison inclus »). Une boîte : ligne « Frais de livraison » à la caisse. Plusieurs boîtes : les frais sont partagés à parts égales, chaque boîte affiche « Livraison · ta part (1/N) » et son sous-total l'inclut ; calcul en millimes, le reste va aux premières boîtes, la somme des sous-totaux égale toujours le total ; sous le total : « dont livraison X DT, partagée entre N boîtes ». Montants affichés avec 3 décimales seulement s'il y a des millimes.
- FR-42 Fin de parcours (caisse) : sur grand écran, le reçu à gauche et les actions à droite (colonne qui reste visible) ; sur petit écran, une seule colonne qui défile. Bouton « ← Modifier mes boîtes » ; choix « Livraison (frais) / À emporter (gratuit) », placé juste au-dessus du bouton de paiement avec le champ « Où livrer ? », livraison par défaut ; les frais, le libellé du total de la vitrine et le délai affiché en haut (« livraison estimée 30 min » / « retrait estimé 12 min », exemples) suivent ce choix. En livraison, champ « Où livrer ? » obligatoire : « Payer X DT » reste désactivé avec « Indique où livrer pour payer » tant qu'il est vide. Le bouton de paiement affiche le montant. Confirmation : n° de commande, portions, total, lieu et délai, et « Qui paie quoi » (sous-total par boîte) s'il y a plusieurs boîtes. « Nouvelle commande » remet la vitrine et la caisse à zéro : une seule boîte vide sur le tapis, stock simulé d'origine, livraison par défaut et adresse effacée, gros plan et « Annuler » fermés, chat de Sami fermé et vidé, retour à la vitrine.
- FR-43 Écran cuisine revu : cartes « À lancer » entourées de la couleur d'urgence avec libellé (Urgent / Bientôt) ; bandeau de l'assistant avec « Appliquer » et « Ignorer », et la demande prévue (− ×1,0 +) toujours accessible, même sans assistant ; vitrine filtrée par défaut sur « À surveiller » (épuisé, à retirer, presque vide, fraîcheur avancée, en cuisson), triée par priorité, « Tout » en un clic ; bouton « Retirer le bac » mis en avant quand la durée max est dépassée ; commandes triées par heure, avec mode (Livraison / À emporter + heure), lieu de livraison, contenu boîte par boîte avec le nom de chaque personne, nombre de boîtes à emballer, et action adaptée (« Prête · remettre au livreur » / « Prête · appeler le client »).
- FR-44 Couche d'abstraction du fournisseur : toute capacité d'interprétation ou de conseil externe (LLM, modèle local, autre) passe par une interface de fournisseur distincte de `Recommender` (ADR 0014). Changer de fournisseur = ajouter ou remplacer un adaptateur et sa configuration, sans modifier le métier (moteur, validation, écrans). Aucun fournisseur n'est favorisé a priori.
- FR-45 Autonomie si une clé est expirée ou refusée (ADR 0016) : l'application bascule sans interruption sur `RulesRecommender` et le mode manuel ; cuisine et caisse ne sont jamais bloquées ; l'exploitant est alerté sans que la clé soit exposée ; le retour à l'assistant est automatique après remplacement de la clé.
- FR-46 Vitrine, boîtes et mouvements (souris ou stylet pour le glisser ; au doigt, la grille défile et une touche sur la carte envoie la portion, FR-36). Ambiance : un resto de Sidi Bou Saïd, sans habillage rétro ; ces mouvements et ces sons ne récompensent ni n'orientent aucun choix : le client compose librement. Animations coupées si le système demande de réduire les animations.
  - FR-46a Pile de boîtes : à gauche du tapis, des boîtes vides empilées sur un guéridon en fer forgé bleu ; un clic (ou Entrée au clavier) en prend une : celle du dessus se soulève, la nouvelle boîte arrive sur le tapis par la gauche, le tapis roule et les boîtes existantes glissent d'un cran vers la droite (la plus ancienne est la plus proche de la caisse), puis elle se balance un peu avant de se stabiliser. La pile ne bouge pas quand le tapis part vers la caisse.
  - FR-46b Boîtes : kraft clair, légèrement translucide, ouvertes (sans couvercle ni rabat), **vues à plat, sans vue de trois quarts** (décision de Mouna, 21 déc. ; la pile garde son dessin), identiques sur le bureau et sur mobile ; rangée du haut : ✓ (remplir cette boîte), nom en pastille blanche, × (supprimer) ; intérieur clair séparé en compartiments 2 × 2 où les portions s'affichent (au-delà de quatre, le dernier compartiment dit « +N autres ») ; bouton « Modifier » sous l'intérieur quand la boîte est remplie (ouvre le gros plan, FR-46d), sinon « Clique sur une portion pour la mettre ici ». La boîte active a un bord bleu et son ✓ est pressé. Le tapis est un chemin de carreaux crème à motif bleu. Pas de récapitulatif chiffré au-dessus du tapis.
  - FR-46c Glisser-déposer : l'icône de la portion suit le pointeur et sa carte affiche « En main… » ; les boîtes passent en pointillés avec « Dépose ici », la boîte survolée affiche « Lâche, elle arrive ! » ; en la posant, la boîte s'écrase légèrement puis reprend sa forme. Lâchée hors d'une boîte, la portion revole vers sa carte, qui tremble, et « Raté, la portion retourne en vitrine. Vise une boîte ! » s'affiche. Lâchée sur la pile, elle crée une boîte qui la contient. Un petit « toc » de vaisselle, synthétisé et à volume bas, accompagne chaque portion posée dans une boîte. Quand le tapis part vers la caisse, les lampes se balancent une fois.
  - FR-46d Gros plan : un clic sur l'intérieur d'une boîte remplie (pastille « Modifier ») ouvre la boîte en grand : pour chaque portion, nom, grammage, prix unitaire, − quantité +, prix de la ligne, « Déplacer… vers » une autre boîte et retrait ; « Vider la boîte » et « Terminé » ; fermeture par Échap ou clic à côté ; au clavier, le focus entre dans le gros plan et revient sur la boîte à la fermeture. Cibles d'au moins 44 px.
  - FR-46e Annuler : après une portion en moins, un retrait, un déplacement, une boîte vidée ou supprimée, un bandeau « … · Annuler » reste 8 s au-dessus du tapis ; Annuler remet boîtes et stock comme avant.
  - FR-46g Version mobile (portrait, sous 600 px ; maquette validée par Mouna le 21 déc.) : en-tête fixe qui ne recouvre rien (nom, numéro de téléphone FR-47, ligne « Cuisine ouverte · livraison ~30 min (exemple) » avec « Son : coupé », mention des données simulées) ; le contenu de chaque zone est une carte qui défile sous l'en-tête et au-dessus des onglets du bas (FR-1a). Vitrine : cartes sur deux colonnes, catégories qui défilent de côté, recherche repliée derrière « Chercher », pas de pastille « ×N » (elle prend de la place et oriente le choix). Plateau du bas (sous la vitrine), de haut en bas : « Tu remplis : Boîte N » ; une puce par boîte avec « X portions » dessous (la boîte active est cochée) et « + Nouvelle boîte » ; puis Sami (vignette en bas à gauche, FR-46f), le résumé du plateau (touche = feuille « Mon plateau »), et « Caisse → total ». Tant que rien n'est posé : « Pas encore de boîte » ; le premier « + Ajouter » crée la Boîte 1 et l'annonce (« Boîte 1 créée : … dedans »). Dès deux boîtes, chaque carte dit « + Ajouter à Boîte N » (N = boîte active). Feuille « Mon plateau » : la pile (boîtes à plat) à gauche, puis les boîtes sur le tapis (les mêmes qu'en FR-46b, cibles ≥ 44 px) qu'on fait défiler de côté, total et « Aller à la caisse » ; le gros plan (FR-46d) et le chat (FR-37) sont des feuilles du bas ; « Annuler » (FR-46e) reste 8 s au-dessus du plateau du bas. Pas de glisser-déposer au doigt (FR-36 : la grille doit défiler) : tout se fait par boutons nommés.
  - FR-46f Sami : vignette au visage du logo (le bol), en bas à gauche, avec son prénom ; elle se balance doucement, cligne des yeux et un halo pulse, sans texte incitatif ; un clic ouvre le chat (FR-37). C'est un bouton nommé « Sami, assistant de commande : ouvrir la discussion ».
- FR-47 Téléphone du resto : le numéro de téléphone du resto est affiché dans l'en-tête de chaque zone, en lien « appeler » discret (jamais une action principale, cible ≥ 44 px, libellé accessible « Appeler le resto : … »), pour qui préfère commander par téléphone. Il n'apparaît qu'à cet endroit (pas de ligne « Tu préfères commander par téléphone ? » ailleurs). Le numéro vient de la configuration (`VITE_RESTAURANT_PHONE` à la construction, `frontend/src/config.ts`), jamais d'un composant ; la valeur par défaut est un **numéro fictif d'exemple**, `+216 71 000 000`, annoncé comme tel aux lecteurs d'écran (« numéro d'exemple ») ; à remplacer par le vrai numéro avant toute mise en ligne.
- FR-48 Accès au backoffice par rôles (ADR 0021). Le backoffice (cuisine, paramétrage, journal, comptes) n'est accessible qu'après connexion par prénom et code personnel (4 à 8 chiffres, stocké en BCrypt, jamais en clair ni dans le journal). Trois rôles : Cuisine (alertes, lots, retraits, stock ; paramétrage en lecture), Opérateur (+ réglages à chaud, journal), Administrateur (+ politique du moteur, comptes et rôles). Le client n'a aucun compte ici et ne voit jamais le stock (règle 8). Droits vérifiés côté serveur à chaque appel (rôle relu en base : un changement de rôle ou une désactivation joue tout de suite), jamais seulement en masquant des boutons ; 401 sans connexion, 403 si le rôle ne suffit pas. Session : expire après 8 h ou 30 min d'inactivité ; 5 codes faux de suite bloquent le compte 5 minutes (horloge injectée). Garde-fous : on ne change pas son propre rôle ni son propre statut, il reste toujours un administrateur actif. Comptes de démonstration SIMULÉS créés au démarrage si la table est vide (`sahtek.access.demo-enabled`, à couper en déploiement).
- FR-49 Paramétrage à chaud (ADR 0021). Écran « Paramétrage » : réglages groupés (moteur de lancement, cuisine et fraîcheur, caisse et restaurant), chacun avec son unité, ses bornes, sa valeur du fichier et « Rétablir ». Liste fermée : marge, fenêtre de rythme, horizon de lot, politique (Admin), délai d'escalade, durée max en vitrine, seuil de fraîcheur, heure limite de commande, frais de livraison, emballage par boîte, délais annoncés, téléphone fictif du restaurant (exposé par `/api/checkout/settings` ; le front lit encore `VITE_RESTAURANT_PHONE`, FR-47 : branchement à faire). Le fichier `application.yml` reste la valeur par défaut ; un changement à chaud est une surcharge, sans redémarrage. Enregistrement : résumé avant/après, **raison facultative** (une phrase de 200 caractères au plus, décidé par Mouna le 23 déc. 2026 ; un champ vide est accepté), avertissement pour l'heure limite (appliquée tout de suite), puis bandeau « Annuler » pendant 8 s (même geste que FR-46e). Bornes vérifiées côté serveur ; un lot de changements est tout ou rien. Chaque changement est un événement `SETTING_CHANGED` (clé, avant, après, compte, rôle, raison, heure par l'horloge injectée) du journal en ajout seul ; la valeur en vigueur se rejoue depuis le journal. **Le simulateur lit toujours le fichier seul** : ses chiffres restent reproductibles (règle 5, NFR-5). Hors fichier jamais à chaud : base, flux SSE, fournisseur de langage, structure du catalogue et profils horaires, fuseau, scénario du simulateur. Reste à faire : réglages par portion (lot, seuil, délai) et seuils de Sami (dépend de ADR 0019).
- FR-50 Journal des changements (Opérateur, Admin) : réglages, comptes (création, rôle, statut, nouveau code sans le code), connexions réussies et refusées ; les 200 plus récents, du plus récent au plus ancien, avec qui, quoi, avant, après, pourquoi.
- FR-51 Questions de confirmation de Sami (ADR 0019 ; numéro 47 du document de conception déjà pris par le téléphone). Chaque mot lu dans une position de portion (après « avec », « et », « par », une quantité ou un verbe) reçoit une confiance sans LLM : mot connu 1,00, alias appris 0,90, faute à distance 1 d'un alias 0,80, à distance 2 (mots de 7 lettres et plus) 0,60, sinon non résolu. Au-dessus de `accept-threshold` (0,85) : pas de question ; entre `confirm-threshold` (0,55) et lui : question courte avec boutons ≥ 44 px (« Oui, c'est … », « Non, une autre portion », « Aucune de ces portions ») ; en dessous : « je ne connais pas … » et liste de portions. Au plus `max-questions-per-sentence` (2) questions, les plus incertaines. Jamais de stock dans une question (une portion épuisée est « bientôt de retour »). Tous les seuils sont des HYPOTHÈSES en configuration (`sahtek.recommendation.sami.learning`).
- FR-52 Lexique appris (ADR 0019). La réponse du client est un vote sur un mot isolé (lettres latines, 2 à 24 caractères, 3 mots au plus, ni nombre, ni verbe, ni mot de boîte, ni nom de boîte), un vote par client (session hachée) et par couple mot-portion, plafonné par minute. Une candidate devient « prête à relire » à 5 clients distincts, 80 % d'accord et 2 jours (hypothèses) ; un conflit (une autre portion au-dessus de 25 % des votes) est signalé. **Seul l'administrateur promeut** : Accepter (une seule portion), Mot ambigu (Sami demandera « lequel »), Refuser (jamais re-proposé), Retirer (révocation). Chaque étape est un événement du journal (`SAMI_QUESTION_ANSWERED`, `LEXICON_CANDIDATE_RECORDED`, `LEXICON_ENTRY_PROMOTED`, `…_REJECTED`, `…_REVOKED`), sans phrase ni identifiant de client ; la liste des entrées actives se rejoue depuis le journal. Candidates et votes non promus : effacés après 30 jours. Un alias appris ne remplace jamais un alias de base. L'arabe n'est jamais appris.
- FR-53 Test avec des proches : le chat annonce « Simulation : aucune commande réelle » et la conservation de 30 jours ; un visiteur est limité à 10 messages par minute et 100 par jour (`sahtek.recommendation.sami.chat`, hypothèses), au-delà Sami s'efface et la vitrine reste utilisable (FR-40).
- FR-54 Repli LLM borné de Sami (ADR 0019 § 6, ADR 0023, étape 4). Dernier maillon de la cascade, après les règles, le lexique appris et les questions : seuls les mots en position de portion que rien ne résout sont confiés à l'interface `ProviderClient` (aucun vrai fournisseur ; `kind: NONE` par défaut = zéro appel, `FAKE` = faux fournisseur déterministe pour les essais et le simulateur). Conditions : fournisseur configuré, plafond par session (2 appels par 24 h), plafond quotidien et budget d'entrée du fournisseur (ADR 0015), mot absent du cache exact (clé : mot normalisé + version du catalogue + version du prompt). Demande minimale : catalogue (id et nom) et mots inconnus, jamais la phrase, le stock ni une donnée personnelle ; sortie d'une ligne par mot, validée contre le catalogue. **Une proposition du LLM n'est jamais appliquée seule** : elle devient une question au client (confiance 0,60, `source: LLM`), et ne devient une candidate du lexique que si le client confirme. Toute erreur du fournisseur laisse les règles seules. Le journal reçoit `SAMI_PHRASE_INTERPRETED` (comptes et source RULES / LEARNED / LLM, version du lexique) et `SAMI_LLM_CALLED` (mots, coups de cache, tokens, issue), sans aucun texte du client. Pas de lettres arabes avant la livraison (décision du 23 déc.). Mesure : simulateur de Sami (`docs/simulation/rapport-sami.md`), qui mesure la mécanique avec des clients et un fournisseur fictifs, pas la qualité d'un vrai modèle.
- FR-33 (REPORTÉ) Simulation du rapport micronutritionnel du repas : maquette faite mais désactivée par défaut (réglage microReport), à reprendre après validation des niveaux par un nutritionniste.

## 6. Exigences non fonctionnelles

- NFR-1 Le système fonctionne entièrement sans accès LLM ; c'est le cas nominal de la version livrée (ADR 0013).
- NFR-2 Tout calcul du moteur est couvert par des tests unitaires.
- NFR-3 Scène fluide sur mobile courant ; repli sans 3D sur appareil faible.
- NFR-4 Mises à jour du stock côté client en moins de quelques secondes.
- NFR-5 Reproductibilité : même graine + même config = mêmes résultats.
- NFR-6 Secrets (clé API) hors dépôt.
- NFR-7 Le backoffice (cuisine) est conçu avec le même niveau d'exigence que le front client (voir § 6b).
- NFR-8 Déterministe d'abord, tokens au minimum (ADR 0015). L'optimisation des coûts en tokens est le but technique « backend » du projet. (a) Tout ce que le code déterministe sait faire est fait sans LLM. (b) Un appel à un fournisseur externe, et a fortiori un mode de raisonnement approfondi (« thinking »), n'est déclenché que s'il est pertinent selon un critère explicite et configurable (ADR 0015) ; il est désactivé par défaut. (c) Tout appel a un budget de tokens configurable, un contexte réduit au nécessaire, un cache, un regroupement des appels quand c'est possible, le plus petit modèle suffisant, et une mesure de consommation par adaptateur, rapportée avec la graine et la config (§ 8).

## 6b. Critères de design du backoffice

- Cibles tactiles ≥ 44 px ; texte courant ≥ 14 px ; contraste suffisant.
- Une action principale par carte, nommée par ce qu'elle fait (« Lancer 12 portions »).
- Priorité visible d'un coup d'œil (tri par urgence) ; l'urgence est exprimée par un libellé et une forme, pas par la couleur seule.
- Aucun clignotement ni alerte agressive ; ton calme.
- États vides utiles (« Rien à lancer pour l'instant »).
- Le mode sans assistant ne dégrade pas l'ergonomie : mêmes écrans, bandeau « Mode manuel ».
- À valider avec un vrai utilisateur de cuisine dès que possible.

## 7. Paramètres configurables (valeurs à définir et valider)

Par composant : délai de production, capacité de lot, durée max de qualité en vitrine, taille de portion, coût, prix. Globaux : fenêtre de rythme, marge de sécurité, horizon de lot, heure limite de commande, plafond d'appels assistant, délai d'escalade d'alerte. Quels réglages sont modifiables à chaud, par qui, avec quelles bornes : FR-48 et ADR 0021.

## 8. Métriques d'évaluation

- Nombre et durée des ruptures (portions demandées indisponibles).
- Gaspillage (portions retirées / cuites).
- Avance moyenne des alertes sur la rupture.
- Temps d'attente de préparation.
- Coût d'appels assistant par rush simulé, dont tokens (entrée et sortie) par rush et par commande, et part des décisions prises sans appel à un LLM (objectif principal du backend, NFR-8).

Toujours rapportées avec graine, scénario et configuration.

## 9. Décisions structurantes (les 9 premières ADR ; liste complète dans `docs/adr/README.md`)

1. Monolithe modulaire plutôt que microservices.
2. Journal d'événements en ajout seul.
3. Interface `Recommender` à deux implémentations.
4. Agent en proposition seule, validation par le moteur.
5. Stratégie de repli (mode manuel ; coupe-circuit et plafond seulement si un fournisseur externe est branché, ADR 0013).
6. Scène illustrée à hotspots (SVG/CSS) plutôt que 3D.
7. SSE pour le stock en direct.
8. Pas de Kafka au départ.
9. Horloge injectable.

## 10. Tranches

État et ordre des priorités : `docs/PRIORITES.md`. Les étapes de l'auto-apprentissage de Sami (ADR 0019, FR-51 à FR-54) sont numérotées à part (« Sami, étape 1 à 4 ») : ne pas les confondre avec la tranche 4 ci-dessous. Exception de priorité décidée par Mouna le 21 déc. 2026 : Sami passe avant les tranches 4 et 5.

| # | Tranche | Critère de fin | État (23 déc.) |
|---|---|---|---|
| 1 | Squelette : commande → stock → alerte écran cuisine, CI, Docker | Scénario minimal de bout en bout | Fait |
| 2 | Moteur déterministe + simulateur + baseline | Premiers chiffres comparés | Fait (rapport à regénérer avec le catalogue complet) |
| 3 | Scène illustrée à hotspots, vitrine en direct, caisse | FR-1 à FR-3, FR-5 | Code fait ; validation visuelle par Mouna en attente |
| 4 | Mode manuel et écran cuisine « le passe » | FR-20, bascule sans assistant, imprévus | À faire (maquette B validée le 23 déc.) |
| 5 | Assistant optionnel (règles ; coupe-circuit seulement si un fournisseur externe est branché) + comparaison 3 modes | FR-16 à FR-19, FR-22 | À faire (chat de Sami par règles déjà livré) |
| 6 | Bonus après livraison : scène 3D (React Three Fiber) | Hors échéance du 15 janvier | Bonus |
| 7 | Déploiement gratuit sans carte (Cloudflare Pages, Render, Neon ; ADR 0022), README, rapport, vidéo | Démo publique | Préparée (ADR 0022, `docs/deploiement-gratuit.md`) ; comptes à créer |

## 10b. Calendrier (livraison le 15 janvier 2027)

| Période | Tranche |
|---|---|
| 15-21 déc | 1. Squelette |
| 22-28 déc | 2. Moteur + simulateur (point de contrôle le 28 déc) |
| 29 déc-4 jan | 3. Scène illustrée, vitrine en direct, caisse |
| 5-8 jan | 4. Mode manuel |
| 8-11 jan | 5. Assistant optionnel (coupe-circuit seulement avec un fournisseur externe) (gel des fonctionnalités le 11 jan) |
| 12-15 jan | 7. Déploiement, README, rapport, vidéo |

Calendrier d'origine. Depuis, Sami (auto-apprentissage, étapes 1 à 4), les rôles du backoffice et la version mobile se sont ajoutés (FR-46g, FR-48 à FR-53) ; les tranches 4 et 5 se resserrent d'autant avant le gel du 11 janvier, voir `docs/PRIORITES.md`.

Règles de coupe : sans chiffres du simulateur au 28 déc, rien d'autre ne commence ; sans vitrine en direct au 4 jan, le déploiement gratuit se réduit à Docker Compose local + vidéo. La tranche 6 (3D) est hors échéance.

## 11. Risques

- Illustrations : visuels originaux ou sous licence libre ; s'inspirer d'une ambiance sans copier les visuels ni le design d'un site existant.
- Assets : 1 panorama (ou 3 vues) + 15 à 20 portions détourées, style uniforme ; c'est le poste de temps principal du front.
- Agent peu utile face aux règles : on le montre honnêtement dans le rapport, y compris si le gain est faible.
- Paramètres métier arbitraires : les documenter comme hypothèses.

## 12. Questions ouvertes

- Durée de cuisson et capacité de lot de chaque protéine (hypothèses simulées).
- Volume simulé au rush (commandes par heure).
- Réserve chaude en cuisine : oui/non dans le modèle.
- Langue du README public (FR ou EN).
- Lecture de l'arabe par le chat : tranché le 23 déc. 2026, reportée après la livraison (FR-40).
- Plafond de quantité à la caisse : décidé le 23 déc. 2026, 20 boîtes par commande et 10 éléments par boîte par défaut (lecture à confirmer : 10 éléments par boîte ou par plat), réglable dans le paramétrage de la cuisine (FR-49) ; code à faire.
- Valeurs opérationnelles des 31 portions ajoutées à la maquette (par défaut simulées) : à valider avant de regénérer le rapport du simulateur.
