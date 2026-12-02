# Serveur IA : déploiement et exploitation

Le serveur (`backend/`, Kotlin + Ktor) est le seul endroit où se trouve la clé de l'API Claude.
L'application mobile ne contient aucun secret : elle envoie un **code d'accès** que vous choisissez, saisi une fois dans *Paramètres*.

## Ce que fait le serveur

| Route | Rôle |
|---|---|
| `GET /health` | Vérification de l'hébergeur |
| `GET /v1/me` | Vérifie le code d'accès sans appeler le modèle (bouton « Tester la connexion ») |
| `POST /v1/tutor/reply` | Réponse du professeur et corrections structurées |
| `POST /v1/tutor/evaluate` | Évaluation de fin de séance (6 critères) |
| `POST /v1/writing/evaluate` | Niveau CECRL du courriel rédigé pendant le test de positionnement |

Fonctionnement :
- **Modèle et sortie** : modèle `claude-opus-5-5`, avec une sortie JSON garantie par un schéma.
- **Effort** : `low` pour les répliques (réactivité), `medium` pour les évaluations.
- **Coût** : les consignes pédagogiques sont mises en cache, ce qui réduit le coût des tokens d'entrée répétés.
- **Refus** : repli côté serveur activé (`fallbacks: "default"`, beta `server-side-fallback-2026-07-01`), car il est recommandé pour ce modèle.
  Si le modèle refuse quand même, l'app affiche un message clair et répond hors ligne.
- **Limites par code** : 20 requêtes par minute et un budget quotidien de jetons (402 au-delà, renouvelé chaque jour).
- **Confidentialité** :
  - aucune conversation n'est stockée ni journalisée ; les journaux ne contiennent que des statuts et des compteurs de jetons ;
  - le contexte envoyé est minimal : mode, niveau, consigne de scénario, erreurs fréquentes, 12 derniers messages ; ni nom ni courriel ;
  - par défaut, l'API d'Anthropic n'utilise pas les données envoyées pour entraîner ses modèles.

## Variables d'environnement

| Variable | Obligatoire | Défaut | Rôle |
|---|---|---|---|
| `ANTHROPIC_API_KEY` | oui | | Clé de l'API Claude (console.anthropic.com) |
| `ACCESS_CODES` | oui | | Code(s) d'accès, séparés par des virgules, **16 caractères minimum** (ex. une phrase de passe) |
| `CLAUDE_MODEL` | non | `claude-opus-5-5` | Modèle utilisé |
| `RATE_PER_MINUTE` | non | `20` | Requêtes par minute et par code |
| `DAILY_TOKEN_BUDGET` | non | `400000` | Jetons par jour et par code |
| `PORT` | non | `8080` | Port HTTP (le HTTPS est fourni par l'hébergeur) |

Générer un code d'accès robuste : `openssl rand -base64 24`.

## Déployer sur Google Cloud Run (recommandé : HTTPS inclus, facturation à l'usage, mise en veille automatique)

Prérequis : un compte Google Cloud, l'outil `gcloud`, Docker et le JDK 17+.

```bash
# 1. Construire le serveur et l'image
./gradlew :backend:installDist
docker build -f backend/Dockerfile -t northamerica-northeast1-docker.pkg.dev/PROJET/coach/backend:1 .

# 2. Publier l'image (région Montréal)
gcloud artifacts repositories create coach --repository-format=docker --location=northamerica-northeast1
gcloud auth configure-docker northamerica-northeast1-docker.pkg.dev
docker push northamerica-northeast1-docker.pkg.dev/PROJET/coach/backend:1

# 3. Enregistrer les secrets (jamais en clair dans la commande de déploiement)
printf '%s' 'sk-ant-...' | gcloud secrets create anthropic-api-key --data-file=-
printf '%s' 'votre-code-d-acces-de-16-caracteres-ou-plus' | gcloud secrets create coach-access-codes --data-file=-

# 4. Déployer
gcloud run deploy english-coach --region=northamerica-northeast1 \
  --image=northamerica-northeast1-docker.pkg.dev/PROJET/coach/backend:1 \
  --allow-unauthenticated --max-instances=1 --memory=512Mi \
  --set-secrets=ANTHROPIC_API_KEY=anthropic-api-key:latest,ACCESS_CODES=coach-access-codes:latest
```

`--allow-unauthenticated` concerne seulement l'accès réseau : chaque route, sauf `/health`, exige le code d'accès.
`--max-instances=1` est obligatoire : les limites par code sont gardées en mémoire, et plusieurs instances multiplieraient ces limites.
La commande affiche une adresse `https://english-coach-….run.app`. Dans l'app, ouvrez *Paramètres → Professeur IA* :
1. saisissez l'adresse, puis le code d'accès ;
2. activez « Professeur IA en ligne » ;
3. appuyez sur « Tester la connexion ».

D'autres hébergeurs acceptant une image Docker conviennent (Render, Fly.io, Railway). Il faut un HTTPS public et une seule instance.

## Coût indicatif

Il dépend de l'usage. Tarif de Claude Opus 5.5 : 4 $ par million de tokens en entrée et 20 $ par million en sortie ; une lecture en cache coûte 0,20 $ par million.
- **Une réplique du professeur** : environ 2 à 3 k tokens en entrée (dont les consignes, lues en cache) et quelques centaines en sortie, soit **≈ 1 à 3 ¢**.
- **Une séance de 30 min** (≈ 20 répliques et une évaluation) : **≈ 0,30 à 0,60 $**.
- **20 séances par mois** : **≈ 6 à 12 $**, plus quelques sous d'hébergement Cloud Run.

Ces estimations ne remplacent pas la mesure. Les journaux du serveur indiquent les jetons réellement consommés par requête.
Pour réduire le coût, définissez `CLAUDE_MODEL=claude-sonnet-5-5` (2 $ / 10 $ par million de tokens), après avoir vérifié que la qualité des corrections vous convient.

## Exécution locale

```bash
./gradlew :backend:installDist
ANTHROPIC_API_KEY=sk-ant-... ACCESS_CODES=mon-code-local-assez-long backend/build/install/backend/bin/backend
curl localhost:8080/health
```
L'application exige une adresse `https://` : pour la tester avec un serveur local, passez par un tunnel HTTPS.

## Tests

`./gradlew :backend:test` (13 tests) vérifie, sans appel réel à l'API :
- **la requête envoyée au modèle** : modèle, cache, schéma, effort, repli, aucun paramètre interdit ;
- **le traitement des réponses** : refus, réponse tronquée, erreurs 429, 529 et 500 ;
- **les règles des routes** : authentification, quotas, plafonnement des notes, rejet des niveaux invalides.

**Limite :** ces tests utilisent un faux serveur. Le comportement réel du modèle (qualité des corrections, respect des consignes) se vérifie après le déploiement, avec votre clé.
