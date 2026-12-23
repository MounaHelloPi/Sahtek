# ADR 0021 — Rôles du backoffice et réglages à chaud journalisés

**Statut :** Acceptée (choix de Mouna, 22 déc. 2026, selon les recommandations de la note de conception « Cuisine, rôles et paramétrage » ; « routes » lu comme « rôles »).

## Contexte
L'écran cuisine n'avait aucun contrôle d'accès, et tout réglage (marge, heure limite, tarifs) exigeait de modifier `application.yml` et de redémarrer. Il faut distinguer le chef, l'opérateur et l'administrateur, et pouvoir ajuster certains seuils en plein service sans perdre la reproductibilité des chiffres du simulateur (règle 5) ni la trace de qui a changé quoi.

## Décision
- **Trois rôles** : Cuisine, Opérateur, Administrateur (hiérarchiques). Connexion par prénom et code personnel ; comptes en base, code en BCrypt ; session HTTP (cookie `HttpOnly`, `SameSite=Lax`), 8 h au plus, 30 min d'inactivité ; 5 codes faux = blocage de 5 minutes. Droits vérifiés côté serveur par une annotation `@RequiresRole` et un intercepteur qui relit le compte en base à chaque appel.
- **Réglages à chaud** : liste fermée (`SettingsRegistry`) avec clé, bornes et rôle minimal. La valeur du fichier reste la valeur par défaut ; un changement est une surcharge. La **politique du moteur** et les seuils de Sami sont réservés à l'administrateur. L'**heure limite** est modifiable à chaud, avec avertissement.
- **Raison facultative** à chaque changement (décision de Mouna, 23 déc. 2026 ; elle était obligatoire à la première version, ce n'est pas un questionnaire). Événement `SETTING_CHANGED` (clé, avant, après, compte, rôle, raison, heure) dans le journal en ajout seul (ADR 0002) ; la valeur en vigueur se rejoue depuis le journal. Idem pour `ACCOUNT_CHANGED`, `LOGIN_SUCCEEDED`, `LOGIN_FAILED` (jamais le code).
- **Le simulateur lit le fichier seul** (règle ArchUnit : il ne dépend ni des réglages ni des comptes). Le moteur reste un calcul pur : il reçoit un instantané de valeurs, la politique de lancement est reconstruite quand les réglages changent (`config`).
- **Pas de Spring Security complet** : seulement `spring-security-crypto` (BCrypt). Deux modules `access` et `settings` ne dépendent que du journal.

## Conséquences
- Toute l'API `/api/kitchen/**` exige maintenant une connexion ; la vitrine et la caisse restent publiques.
- Un changement de rôle ou une désactivation joue tout de suite sur les sessions ouvertes.
- Les comptes de démonstration sont SIMULÉS, créés au démarrage si la table est vide ; leurs codes viennent de variables d'environnement avec des valeurs de démonstration. `sahtek.access.demo-enabled` doit être coupé avant tout déploiement (tranche 7).
- Le cookie `SameSite=Lax` tient lieu de protection CSRF tant que l'API n'accepte que du JSON ; à revoir si un formulaire HTML est ajouté.
- Les comptes sont une table modifiable, pas un flux d'événements : le journal garde la trace des changements, pas l'état.
- Pas encore : réglages par portion (lot, seuil, délai) et relecture de Sami (dépend de l'auto-apprentissage, ADR 0019, non codé).
