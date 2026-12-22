# Déployer Sahtek gratuitement, sans carte bancaire

Décision : ADR 0022 (AWS écarté). Trois services : **Neon** (base), **Render** (backend Docker), **Cloudflare Pages** (front). Données **simulées**, aucune commande réelle. Rien n'est déployé par le code : les étapes ci-dessous sont à faire par Mouna, dans cet ordre (la base, puis le backend, puis le front, puis un dernier réglage).

> Si un service demande une carte bancaire à l'inscription, arrête-toi et préviens : les offres gratuites peuvent changer. Vérifie aussi les limites actuelles sur le site de chaque fournisseur.

## Ce que tu dois savoir avant
- Le backend **s'endort** après un moment sans visite ; la première requête met 1 à 2 minutes à répondre. Ouvre l'adresse du backend 2 minutes avant une démonstration.
- Le flux de la vitrine en direct (SSE) est coupé pendant la veille et se rétablit tout seul.
- Le code personnel de l'admin fait **4 à 8 chiffres**. Choisis-en un que tu n'utilises nulle part ailleurs ; il ne va jamais dans le dépôt.

## 1. Neon : la base (comptes à créer : Neon)
1. Crée un compte sur neon.tech (connexion GitHub possible), puis un projet (région : Europe, ex. Francfort). Nom de base : `sahtek`.
2. Dans le tableau de bord, bouton **Connect**. **Décoche « Connection pooling »** pour obtenir l'hôte **direct** (sans `-pooler` dans le nom) : Flyway, qui crée les tables au démarrage, en a besoin.
3. Note trois valeurs : l'hôte, le nom d'utilisateur, le mot de passe. Tu en feras :
   - `SAHTEK_DB_URL` = `jdbc:postgresql://<hôte>/<base>?sslmode=require`
   - `SAHTEK_DB_USER` = l'utilisateur
   - `SAHTEK_DB_PASSWORD` = le mot de passe

## 2. Render : le backend (compte à créer : Render)
1. Crée un compte sur render.com (connexion GitHub). Autorise l'accès au dépôt `MounaHelloPi/Sahtek`.
2. **New → Web Service** → ce dépôt, branche `main` (après fusion de la PR).
3. Réglages : Language **Docker** ; Root Directory `backend` ; Dockerfile Path `./Dockerfile` ; Instance Type **Free**.
4. Dans « Advanced », **Health Check Path** : `/api/catalog`.
5. **Environment Variables** :

| Variable | Valeur |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `production` |
| `SAHTEK_DB_URL` | voir Neon, étape 3 |
| `SAHTEK_DB_USER` | voir Neon |
| `SAHTEK_DB_PASSWORD` | voir Neon |
| `SAHTEK_ADMIN_PIN` | ton code admin, 4 à 8 chiffres |
| `SAHTEK_ALLOWED_ORIGINS` | à remplir à l'étape 4 (adresse du front) |

6. Lance le déploiement (le premier build prend plusieurs minutes). Note l'adresse `https://<nom>.onrender.com`.
7. Vérifie : `https://<nom>.onrender.com/api/catalog` renvoie du JSON, et `https://<nom>.onrender.com/kitchen.html` affiche la connexion (prénom **Mouna** + ton code).

Si le démarrage échoue avec « Could not resolve placeholder SAHTEK_ADMIN_PIN » : la variable manque. Si l'erreur parle de mémoire, vois « Réglage mémoire » plus bas.

## 3. Cloudflare Pages : le front (compte à créer : Cloudflare)
1. Crée un compte sur cloudflare.com (sans carte). **Workers & Pages → Create → Pages → Connect to Git** → le dépôt Sahtek.
2. Réglages de build : Framework **Vite** (ou aucun) ; Root directory `frontend` ; Build command `npm ci && npm run build` ; Output directory `dist`.
3. Variables d'environnement (production) :

| Variable | Valeur |
|---|---|
| `VITE_API_URL` | `https://<nom>.onrender.com` (sans barre finale) |
| `NODE_VERSION` | `24` |
| `VITE_RESTAURANT_PHONE` | facultatif ; sinon le numéro fictif +216 71 000 000 |

4. Déploie. Note l'adresse `https://<projet>.pages.dev`.

## 4. Dernier réglage : autoriser le front
Retourne dans Render → Environment, mets `SAHTEK_ALLOWED_ORIGINS` = `https://<projet>.pages.dev` (sans barre finale), et laisse Render redémarrer. Sans cela, le navigateur bloque les appels du front vers le backend (erreur CORS dans la console).

## Vérifications finales
- La vitrine charge le catalogue et une commande de test passe.
- `kitchen.html` (sur l'adresse Render) : connexion Mouna, puis les onglets.
- Les codes 1111, 2222 et 3333 **ne marchent pas** : c'est voulu.

## Réglage mémoire
L'image fixe les options Java pour 512 Mo (tas à 60 % de la mémoire, ramasse-miettes série, compilation légère). Pour les changer sans modifier le code, définis la variable `JAVA_OPTS` dans Render (elle remplace la valeur de l'image). Ces valeurs sont des hypothèses : mesure la mémoire réellement utilisée dans l'onglet Metrics de Render avant de les resserrer.

## Reste à vérifier au premier déploiement
- Temps réel de réveil du backend et de Neon.
- Fonctionnement du flux SSE à travers le proxy de Render après un réveil.
- `pg_trgm` sur Neon, seulement quand la tranche 4 de Sami l'exigera (ADR 0020).
