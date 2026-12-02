# Contrat du backend IA

L'application n'embarque **aucune clé**. Elle appelle un backend que vous hébergez (HTTPS obligatoire),
qui détient la clé du fournisseur de modèle (Claude, ou autre), applique quotas et limites, et n'utilise
pas les échanges pour l'entraînement sauf si `allow_training` vaut `true`.

Adresse configurée dans *Profil et paramètres → Professeur IA*, avec le **code d'accès** (en-tête `Authorization: Bearer <code>`,
stocké chiffré par l'Android Keystore). Activer aussi le consentement « Professeur IA en ligne ».
Implémentation de référence : `backend/` (voir docs/BACKEND.md). Toutes les routes, sauf `/health`, renvoient 401 sans code valide.

## POST `{base}/v1/tutor/reply`

Requête :
```json
{
  "mode": "MORTGAGE_CLIENT",
  "level": "B1",
  "scenario_brief": "You are Alex, an English-speaking first-time home buyer…",
  "recurring_mistakes": ["I am agree → I agree"],
  "target_vocabulary": [],
  "history": [{"role": "tutor", "content": "Hello, I'm looking to buy…"}],
  "user_message": "What is your annual income?",
  "allow_training": false
}
```
`mode` ∈ FREE, EVERYDAY, PROFESSIONAL, MORTGAGE_CLIENT, MEETING, FINANCE_DISCUSSION, LISTENING ·
`level` ∈ A1…C2 ou null · `history` ≤ 12 tours, rôles `user` / `tutor` / `system`.

Réponse 200 :
```json
{
  "message": "I make about ninety thousand a year. Is that enough?",
  "corrections": [{
    "original": "I am agree", "corrected": "I agree",
    "explanation_fr": "« agree » est un verbe : pas d'auxiliaire « be ».",
    "natural_alternative": "That works for me.",
    "practice_sentence": "I agree with your recommendation.",
    "category": "grammar"
  }],
  "usage": {"input_tokens": 812, "output_tokens": 96}
}
```
`category` ∈ grammar, vocabulary, syntax, pronunciation, verb_tense, preposition, idiom.

Codes : `401` code d'accès refusé · `402` quota quotidien épuisé · `422` refus du modèle · `429` limite atteinte ·
`502/503` service IA indisponible. Dans tous ces cas, l'app bascule sur le professeur hors ligne et affiche la raison.

## POST `{base}/v1/tutor/evaluate` — évaluation de fin de séance
Requête : `{"mode", "level", "scenario_brief", "criteria": [..], "history": [{"role":"user"|"tutor","content"}]}`.
Réponse : `fluency`, `vocabulary`, `grammar`, `comprehension`, `professionalism`, `clarity` → `{"score": 1–5 | null, "comment_fr"}`,
plus `strengths_fr[]` et `improvements_fr[]` (3 au plus chacun). `score: null` = pas assez d'éléments pour juger. L'évaluation n'est jamais simulée hors ligne.

## POST `{base}/v1/writing/evaluate` — courriel du test de positionnement
Requête : `{"prompt", "text"}`. Réponse : `{"level": "A1"…"C2" | null, "rationale_fr", "corrections": [{"original","corrected","explanation_fr"}]}`.
Texte de moins de 20 mots : `level: null` sans appel au modèle. Un niveau obtenu remplace l'auto-évaluation de l'expression écrite (méthode « Évalué par l'IA »).

## GET `{base}/v1/me` — test de connexion
Réponse : `{"ok": true, "used_tokens_today", "daily_token_budget"}`. N'appelle pas le modèle.

## Consignes à donner au modèle (côté backend)
Parler principalement anglais, au niveau indiqué ; une seule question à la fois ; ne pas donner les réponses à la place
de l'apprenant ; dans les simulations, rester dans le rôle de `scenario_brief` ; ne signaler dans `corrections` que les
erreurs importantes, avec l'explication en français ; ne jamais surévaluer le niveau.

Les consignes réellement envoyées au modèle sont dans `backend/src/main/kotlin/com/englishcoachai/backend/Prompts.kt`.
