# Contrat du backend IA

L'application n'embarque **aucune clé**. Elle appelle un backend que vous hébergez (HTTPS obligatoire),
qui détient la clé du fournisseur de modèle (Claude, ou autre), applique quotas et limites, et n'utilise
pas les échanges pour l'entraînement sauf si `allow_training` vaut `true`.

Adresse configurée dans *Profil et paramètres → Professeur IA*. Activer aussi le consentement « Professeur IA en ligne ».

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

Codes : `429` limite atteinte · `402` quota épuisé · `5xx` indisponible. Dans tous ces cas, l'app bascule sur le professeur hors ligne.

## Consignes à donner au modèle (côté backend)
Parler principalement anglais, au niveau indiqué ; une seule question à la fois ; ne pas donner les réponses à la place
de l'apprenant ; dans les simulations, rester dans le rôle de `scenario_brief` ; ne signaler dans `corrections` que les
erreurs importantes, avec l'explication en français ; ne jamais surévaluer le niveau.

Prévu en phases 5 et 6 : un backend de référence, la transcription (STT) et la synthèse (TTS) côté serveur, et l'évaluation de fin de simulation.
