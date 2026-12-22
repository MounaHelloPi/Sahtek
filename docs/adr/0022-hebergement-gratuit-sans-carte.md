# ADR 0022 — Hébergement gratuit sans carte bancaire, AWS écarté

**Statut :** Acceptée (choix de Mouna, 22 déc. 2026 : « sans carte bancaire, AWS à écarter »).

## Contexte
La tranche 7 prévoyait un déploiement AWS. Mouna ne veut ni carte bancaire ni risque de facture. Le projet est un portfolio à données simulées : une démo publique qui dort quand personne ne la visite suffit.

## Décision
- **Front** (React, statique) : Cloudflare Pages.
- **Backend** (Spring Boot, image Docker) : Render, offre gratuite de service web.
- **Base** : Neon (PostgreSQL), offre gratuite. Connexion directe (pas le « pooler »), pour que Flyway fonctionne.
- Profil Spring `production` : un seul compte admin dont le code vient de `SAHTEK_ADMIN_PIN` (sans valeur par défaut), pas de comptes de démo, CORS limité à l'origine du front.
- Le front lit l'adresse du backend dans `VITE_API_URL` (vide par défaut : même origine, comme en local). Le backoffice (`kitchen.html`) reste servi par le backend, donc ses cookies restent de même origine.
- JVM réglée pour 512 Mo (tas à 60 %, ramasse-miettes série, compilation légère).

## Conséquences
- **Réveil** : après ~15 min sans visite, Render endort le backend ; la première requête attend 1 à 2 min. Neon se met aussi en veille et se réveille en quelques secondes. Le README doit le dire, et la vidéo de démo ne dépend pas du réveil.
- **SSE** : la veille coupe le flux de la vitrine ; `EventSource` se reconnecte seul et reçoit l'état complet (ADR 0007).
- **Mémoire** : 512 Mo pour une JVM Spring Boot est juste. Pas de LLM ni de modèle local (déjà le cas, ADR 0013).
- **Données** : l'offre gratuite de Neon est limitée en stockage ; le journal en ajout seul (ADR 0002) y tient pour une démo. Sans valeur de cible chiffrée ici (règle 5) : à mesurer.
- **`pg_trgm`** (ADR 0020, tranche 4 de Sami) : Neon propose l'extension, mais cela reste à vérifier au moment de l'ajouter. Aucune migration actuelle n'en a besoin.
- Les métriques du simulateur ne changent pas : elles viennent du simulateur, pas de l'hébergement.
- Aucun déploiement n'est lancé par le code : Mouna crée les comptes et saisit les variables (`docs/deploiement-gratuit.md`).
- Si les offres gratuites changent, relire le guide : conditions et limites sont à vérifier sur les sites des fournisseurs à la date du déploiement.
