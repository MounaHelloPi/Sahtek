# Déployer Sahtek gratuitement, sans carte bancaire

Décision : ADR 0022 (AWS écarté). Trois services : **Neon** (base), **Render** (backend Docker), **Cloudflare Pages** (front). Données **simulées**, aucune commande réelle. Les comptes et les secrets sont à créer par Mouna, dans cet ordre (la base, puis le backend, puis le front, puis un dernier réglage). Ensuite la mise en ligne est **automatique** : à chaque fusion sur `main`, une fois la CI verte, le workflow `.github/workflows/deploy.yml` redéploie le backend et le front (voir « Mise en ligne automatique »).

> Vérifié le 24 déc. 2026 sur les pages officielles : Neon Free (100 h de calcul/mois, 1 Go, veille après 5 min), Render Free (750 h/mois, veille après 15 min, réveil ~1 min). **Non vérifiable** : si Render ou Neon exigent une carte à l'inscription (leurs pages ne le disent pas ; Cloudflare Pages non plus). Les cartes prépayées/virtuelles tunisiennes passent parfois, mais rien n'est garanti : si un service refuse, préviens-moi, je propose une alternative.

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
2. **New → Web Service** → ce dépôt, branche `main`. Dans « Auto-Deploy », choisis **Off** : c'est GitHub Actions qui déclenche le déploiement, après la CI (étape A plus bas).
3. Réglages : Language **Docker** ; Root Directory `backend` ; Dockerfile Path `./Dockerfile` ; Instance Type **Free**.
4. Dans « Advanced », **Health Check Path** : `/api/catalog`.
5. **Environment Variables** :

| Variable | Valeur |
|---|---|
| `SPRING_PROFILES_ACTIVE` | `production` |
| `SAHTEK_DB_URL` | voir Neon, étape 3 |
| `SAHTEK_DB_USER` | voir Neon |
| `SAHTEK_DB_PASSWORD` | voir Neon |
| `SAHTEK_ADMIN_PIN` | mot de passe admin de départ, **12 caractères minimum avec lettres et chiffres** (lu seulement au premier démarrage sur base vide) |
| `SAHTEK_ALLOWED_ORIGINS` | à remplir à l'étape 4 (adresse du front) |

6. Lance le déploiement (le premier build prend plusieurs minutes). Note l'adresse `https://<nom>.onrender.com`.
7. Vérifie : `https://<nom>.onrender.com/api/catalog` renvoie du JSON, et `https://<nom>.onrender.com/kitchen.html` affiche la connexion (prénom **Mouna** + ton code).

Pour changer le mot de passe ensuite : connecte-toi au backoffice, onglet Comptes, « Nouveau mot de passe… ». Changer la variable dans Render ne le change pas, car le compte est déjà enregistré en base. L'ancien code à chiffres continue de marcher jusqu'à ce que tu le remplaces.

Si le démarrage échoue avec « Could not resolve placeholder SAHTEK_ADMIN_PIN » : la variable manque. Si l'erreur parle de mémoire, vois « Réglage mémoire » plus bas.

## 3. Cloudflare Pages : le front (compte à créer : Cloudflare)
1. Crée un compte sur cloudflare.com (sans carte). **Workers & Pages → Create → Pages → Upload your assets** (Direct Upload), nomme le projet (ex. `sahtek`) et envoie un dossier vide ou n'importe quel fichier : cela crée le projet. Le vrai contenu viendra de GitHub Actions. Note l'adresse `https://<projet>.pages.dev`.
2. Crée un **jeton d'API** : My Profile → API Tokens → Create Token → modèle « Edit Cloudflare Workers » ou droit personnalisé **Account › Cloudflare Pages › Edit**. Note aussi l'**Account ID** (page d'accueil du compte, colonne de droite).

## 4. Dernier réglage : autoriser le front
Retourne dans Render → Environment, mets `SAHTEK_ALLOWED_ORIGINS` = `https://<projet>.pages.dev` (sans barre finale), et laisse Render redémarrer. Sans cela, le navigateur bloque les appels du front vers le backend (erreur CORS dans la console).

## Mise en ligne automatique (GitHub Actions)
Dans GitHub : dépôt Sahtek → Settings → Secrets and variables → Actions.

**A. Secret** (onglet Secrets → New repository secret) :
| Nom | Valeur |
|---|---|
| `RENDER_DEPLOY_HOOK_URL` | Render → ton service → Settings → Deploy → **Deploy Hook** (URL secrète, à ne montrer à personne) |
| `CLOUDFLARE_API_TOKEN` | le jeton de l'étape 3.2 |
| `CLOUDFLARE_ACCOUNT_ID` | l'Account ID de l'étape 3.2 |

**B. Variables** (onglet Variables → New repository variable, non secrètes) :
| Nom | Valeur |
|---|---|
| `CLOUDFLARE_PAGES_PROJECT` | le nom du projet Pages (ex. `sahtek`) |
| `VITE_API_URL` | `https://<nom>.onrender.com` (sans barre finale) |
| `VITE_RESTAURANT_PHONE` | facultatif ; sinon le numéro fictif +216 71 000 000 |

Ensuite : chaque fusion sur `main` lance la CI ; si elle est verte, le workflow « Mise en ligne » redéploie. Tu peux aussi le lancer à la main (onglet Actions → Mise en ligne → Run workflow). Un secret manquant ne fait pas échouer : l'étape correspondante est simplement ignorée (message dans le journal).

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
