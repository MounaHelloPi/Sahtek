# ADR 0026 — Saisie des commandes par téléphone : voix, moteur remplaçable, données sur l'appareil

**Statut :** Proposée (à valider par Mouna).

## Contexte
Selon les livreurs, le restaurant reçoit plus de commandes par téléphone que par le site. Mouna travaille seule et veut que Sami comprenne sa voix (français et tunisien mêlés) et en tire des commandes. Contraintes données : aucun service payant ; entraîner et exécuter un modèle en local ; le cœur fonctionne sans LLM (règle 1) ; Sami propose, la personne dispose, et le serveur valide chaque commande (règle 2).

## Décision
- **Canal de saisie, pas nouveau chemin de commande.** L'écran « Commande par téléphone » (backoffice, rôle cuisine) produit un brouillon que Mouna corrige puis valide. La validation passe par `OrderService.place`, comme le site (mêmes contrôles : plafonds, variantes, téléphone) ; la commande porte `source = PHONE` et rejoint la même liste que celles du site.
- **Compréhension par règles, sans LLM.** `SamiParser` (mode dictée) + `PhoneDictation` (téléphone, livraison/à emporter, adresse). En dictée, aucun mot n'est ignoré en silence : un mot non compris est signalé, jamais deviné ; un mot proche d'un plat donne une question avec options.
- **Reconnaissance vocale = interface remplaçable** (`SamiSpeech.engines`, côté navigateur). Deux moteurs gratuits, aucun favori :
  - *Navigateur* (Web Speech API) : aucun logiciel à installer, mais l'audio part chez l'éditeur du navigateur (Google pour Chrome, Microsoft pour Edge) ; l'écran le dit. Le tunisien n'est pas garanti ; non vérifié sur l'Android ni l'Asus de Mouna.
  - *Modèle local* (`tools/stt-local/serveur.py`, faster-whisper, MIT) : l'audio ne quitte pas l'ordinateur ; modèle de base à la précision faible sur le tunisien, d'où un modèle affiné plus tard. Non essayé dans l'environnement de développement.
  Brancher un modèle réglé sur sa voix = changer le chemin du modèle ou ajouter une entrée à `engines`.
- **Comparaison honnête.** 20 phrases de test, tirées une fois (graine fixe), jamais utilisées pour entraîner. L'écran calcule l'erreur de mots par moteur seulement quand Mouna les a lues. **Aucun taux d'erreur n'est annoncé avant cette mesure** (règle 5).
- **Collecte facultative, sur l'appareil.** Désactivée par défaut. Activée, chaque dictée corrigée (audio + texte juste, sans numéro ni adresse dans le texte) est gardée dans IndexedDB du navigateur, jamais envoyée au serveur ; export ZIP et « Tout effacer » toujours disponibles. Elle sert à affiner un modèle ensuite ; l'entraînement n'est pas dans cette étape.
- **Hors périmètre ici** : numéro de téléphone réel, enregistrement des clients, lettres arabes.

## Conséquences
- Mots des produits du chariot (prêt à cuisiner, goûters) : compris par alias générés depuis le nom, pas appris dans le lexique (limite connue).
- Enregistrer la voix d'un client : non, en l'état. Avant tout numéro réel ou enregistrement de clients, avis d'un avocat tunisien (loi 2004-63 : consentement écrit, déclaration à l'INPDP, transfert à l'étranger soumis à autorisation).
- Un moteur navigateur envoie l'audio à un tiers : à n'utiliser que sur ta propre voix.
- La règle 2 de CLAUDE.md (« Sami propose, le client dispose ») vaut ici avec la personne qui saisit ; à reformuler si Mouna le souhaite.
