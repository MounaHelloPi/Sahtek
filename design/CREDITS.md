# Crédits

## Bruit de talons (entrée → vitrine, SPEC FR-38)

- Source : Pixabay, « High heels clicking on a hard floor », auteur **dragon-studio**.
  Page de téléchargement d'origine : `https://cdn.pixabay.com/download/audio/2026/04/06/audio_1f201fa7d5.mp3` (fichier `dragon-studio-high-heels-clicking-on-a-hard-floor-515263.mp3`).
- Licence : Pixabay Content License (résumé : https://pixabay.com/service/license-summary/). Ce n'est pas du CC0. Usage libre et gratuit, attribution non obligatoire (donnée ici par courtoisie) ; **interdit** : vendre ou redistribuer le contenu seul (« standalone »), c'est-à-dire sans effort créatif et sous une forme substantiellement identique.
- Usage ici : 4 pas extraits et intégrés dans la maquette (`design/maquette/Main.dc.html`, encodés dans le code) et repris dans le front (`frontend/src/effects/heels.ts`, base64) ; le fichier d'origine n'est **pas** dans le dépôt. Ne pas ajouter le fichier brut au dépôt ni le proposer en téléchargement.
- Limite : le texte légal complet (pixabay.com/service/terms/) n'a pas été relu dans son intégralité ; à vérifier avant tout usage commercial. Pour une licence CC0, remplacer l'extrait.

## Son de la caisse (confirmation de commande)

- Source : Pixabay, « Cash Register Purchase » (2 s), mis en ligne par **freesound_community**, crédité sur la page à **Zott820 (Freesound)**. Page : https://pixabay.com/sound-effects/film-special-effects-cash-register-purchase-87313/
- Licence : Pixabay Content License (résumé : https://pixabay.com/service/license-summary/), « Free for use » selon la page. Même réserve que pour les talons : interdit de redistribuer le son seul. Texte légal complet non relu ; à vérifier avant tout usage commercial.
- Choix : Mouna, 18 déc. 2026 (le son « Cash Register Kaching » de DRAGON-STUDIO, 1 s, n'est pas retenu).
- Usage : `playCashRegister()` (`frontend/src/effects/audio.ts`), une fois après la confirmation de la commande ; charge `frontend/public/sounds/cash-register.mp3`. Sans ce fichier, aucun son : la commande n'en dépend pas.
- Fichier : **à déposer par Mouna** à `frontend/public/sounds/cash-register.mp3` (téléchargement depuis le conteneur cloud impossible : Cloudflare et `cdn.pixabay.com` bloqués).

## Fond sonore de l'entrée

Deux enregistrements bouclés, à déposer dans `frontend/public/sounds/` : `mouettes.mp3` (matin, goûters) et `cigales.mp3` (soir, prêt à cuisiner). Tant qu'ils sont absents, l'entrée reste silencieuse. À renseigner ici au dépôt : titre, auteur, page source et licence (Pixabay : utilisation commerciale permise, sans attribution obligatoire).

- Mouettes : à choisir sur https://pixabay.com/sound-effects/search/seagull/ — source : _à compléter_
- Cigales : à choisir sur https://pixabay.com/sound-effects/search/cicada/ — source : _à compléter_
