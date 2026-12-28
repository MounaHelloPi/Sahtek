# Garder le serveur éveillé (Render Free)

Render Free endort le serveur après 15 min sans visite (réveil ≈ 40 s).

- **Ping GitHub Actions** (`.github/workflows/garder-eveille.yml`) : insuffisant seul. Mesuré le 28 déc. 2026 : GitHub espace les exécutions planifiées de 4 à 8 h, pas 5 min.
- **Ping externe gratuit (sans carte)** : cron-job.org, tâche `GET https://sahtek.onrender.com/api/ping` toutes les 5 min, avec notification e-mail en cas d'échec. La route répond 200 sans toucher la base Neon. Compte créé par Mouna.
- Le site (Cloudflare Pages) n'a pas ce problème : toujours éveillé.
