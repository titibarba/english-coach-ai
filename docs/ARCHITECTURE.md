# Architecture technique

## Pile
Kotlin 2.0 · Jetpack Compose · Material 3 (navigation adaptative) · MVVM · Coroutines/Flow · Room 2.6 + SQLCipher ·
DataStore · Hilt · Retrofit/OkHttp + kotlinx.serialization · Navigation Compose typée · WorkManager.
minSdk 26 (Android 8.0) · targetSdk 35.

## Modules

```
app                      Application, MainActivity, NavHost, navigation adaptative (barre / rail)
build-logic/convention   Plugins Gradle partagés (android.library, compose, feature, hilt, jvm)

core/model         (JVM)  Modèles de domaine purs : CECRL, compétences, modes, vocabulaire, erreurs…
core/pedagogy      (JVM)  Logique pédagogique pure : SM-2, séances, trame et générateur du plan de 12 semaines,
                          sélection adaptative des exercices, vérification des réponses, régularité
core/evaluation    (JVM)  Moteur d'évaluation : banque du test de positionnement, notation par compétence
core/common               Dispatchers, portée applicative, horloge injectable
core/designsystem         Thème clair/sombre, composants, graphique, synthèse vocale de l'appareil
core/database             Room chiffré (SQLCipher), 19 tables, DAO, migrations, gestion de clé Keystore
core/datastore            Préférences et consentements
core/ai                   Abstraction IA : fournisseur backend, fournisseur hors ligne, limiteur, suivi d'usage
core/data                 Dépôts (seule API vue par l'UI), contenu initial, confidentialité (export/suppression)
core/notifications        Rappel quotidien WorkManager, report « Plus tard »
core/speech               Micro, reconnaissance vocale Android (en-CA), enregistrement WAV, réécoute

feature/*                 Un module par domaine d'écran : dashboard, program, lesson, tutor (+ vocal),
                          pronunciation, listening, grammar, vocabulary, finance, simulation, history,
                          progress, settings, onboarding (accueil), assessment (test de positionnement)
```

Règles de dépendance :
`feature → core:data / designsystem / model` ; jamais `feature → feature` ni `feature → database`.
L'app compose les écrans et fournit les callbacks de navigation. `core:pedagogy` et `core:model` n'ont aucune
dépendance Android et sont testés en JVM pur.

Correspondance avec les séparations demandées : UI = `feature/*` + `designsystem` ; logique pédagogique = `pedagogy` ;
utilisateurs = `UserRepository` ; moteur d'évaluation = `evaluation` ;
vocabulaire = `VocabularyRepository` + SM-2 ; conversation vocale = `feature/tutor` (+ `core/speech` en phase 6) ;
IA = `core/ai` ; stockage = `database` + `datastore`.

## Flux de données
`Écran Compose ← StateFlow ← ViewModel (Hilt) ← Dépôt (core:data) ← DAO Room / DataStore / TutorGateway`

Les écrans observent des `Flow` Room : toute écriture (révision, conversation) met à jour le tableau de bord
et les statistiques sans rafraîchissement manuel.

## Base de données (version 3, schémas exportés dans `core/database/schemas`)
Les 17 entités demandées, plus 2 tables pour les listes de vocabulaire personnalisées :

| Table | Rôle |
|---|---|
| user_profile | Profil (objectif quotidien, jours/semaine) |
| language_level | Niveau CECRL **par compétence**, historisé, lié à l'évaluation source, avec sa **méthode** (test, auto-évaluation, IA) |
| learning_goal, learning_plan | Objectifs et plan de 12 semaines (personnalisation JSON) |
| lesson, lesson_progress | Leçons et progression ; `currentStepIndex` permet la reprise |
| vocabulary_item | Terme, traduction, définition, API, audio, exemple, CECRL, catégorie, état SM-2 |
| vocabulary_review | Journal de chaque révision |
| vocabulary_list, vocabulary_list_item | Listes personnalisées ; liste système « Finance and Mortgage Vocabulary » |
| grammar_exercise, listening_exercise | Bibliothèques d'exercices (code unique) |
| conversation_session, conversation_message | Conversations (suppression en cascade) |
| pronunciation_attempt | Tentatives ; score de **transcription**, pas d'« accent » |
| assessment | Évaluations (placement, hebdo, mensuelle, simulation) |
| user_mistake | Erreurs catégorisées, compteur d'occurrences (erreurs récurrentes) |
| professional_scenario | Scénarios de simulation et consigne de jeu de rôle |
| daily_learning_activity | Temps et activité par jour (unique par utilisateur et par jour) |

Clés étrangères avec `CASCADE` ou `SET NULL`, index sur toutes les colonnes de jointure et de tri.
Migrations : `Migrations.ALL`. La v1 → v2 ajoute `language_level.method` et est vérifiée par `MigrationTest`
(schéma v1 réel, données conservées). Règle du projet : aucune migration destructive, et un test par montée de version.

Contenu initial (`core/data/src/main/assets/seed`, version 2) : 51 entrées de vocabulaire (31 finance, 10 professionnel,
10 quotidien), 5 scénarios, 44 exercices de grammaire (4 par thème, A1 à B2). Le chargement est idempotent et n'écrase jamais la progression.

## Test de positionnement (phase 2)
Module `core/evaluation`, en Kotlin pur. Il contient 70 questions originales et 30 énoncés « Je peux… », de A1 à C1.

| Compétence | Méthode | Détail |
|---|---|---|
| Vocabulaire, grammaire | Test | 3 questions par niveau, 4 choix |
| Compréhension écrite | Test | 1 texte par niveau, 3 questions |
| Compréhension orale | Test | 1 extrait par niveau lu par la voix de l'appareil (débit croissant), 2 écoutes, 2 questions. Si aucune voix anglaise n'est installée : « Non évalué » |
| Expression écrite | Auto-évaluation | Plus un courriel rédigé, conservé pour une notation par l'IA (phase 5) |
| Expression orale, prononciation, fluidité | Auto-évaluation | Mesure vocale prévue en phase 6 |

Règles anti-surévaluation (toutes testées) :
- un niveau est validé avec au moins 2/3 de bonnes réponses, et tous les niveaux inférieurs doivent l'être aussi ;
- le test d'une compétence s'arrête au premier échec ; C2 n'est jamais attribué ;
- l'auto-évaluation est plafonnée au meilleur niveau de compréhension mesuré ;
- un échec dès A1 est affiché « A1 pas encore acquis » ;
- **aucun niveau global** n'est attribué ; un « niveau de travail » (médiane basse des compétences mesurées) adapte les cours et le professeur ;
- simulation : sur 2 000 tests passés en répondant au hasard, moins de 1 % des résultats dépassent A2.

Résultat : niveaux par compétence et méthode, priorités (3 compétences les plus faibles), points de grammaire
à revoir, nouveau plan actif (l'ancien est archivé). Une réévaluation est proposée après 28 jours, et l'historique est conservé.

## Moteur pédagogique et cours guidé (phase 3)
`PlanGenerator` transforme la trame en leçons quotidiennes (12 semaines × jours/semaine du profil). Il est déterministe.
- **Contenu concret de chaque leçon** : catégorie de vocabulaire, mode de conversation, thème de grammaire,
  scénario professionnel, bilan.
- **Personnalisation** :
  - niveau de contenu = niveau de travail, un cran plus haut en seconde moitié (plafonné à C1) ;
  - thèmes de grammaire faibles un jour sur deux ;
  - écoute active un jour sur deux si la compréhension orale est prioritaire.
- **Évolution du plan** :
  - le plan est créé à la demande (plan par défaut sans évaluation) ;
  - une réévaluation crée un nouveau plan qui reprend à la semaine atteinte ;
  - « Prolonger de 4 semaines » ajoute des semaines ciblées sur la compétence la plus faible.

`LessonRunViewModel` enchaîne les étapes retenues pour la durée choisie (10, 15, 30 ou 45 min).
- **Minuterie** indicative, sans pénalité.
- **Reprise** : `lesson_progress.currentStepIndex` est enregistré à chaque étape ; un cours interrompu reprend à l'étape en cours.
- **Temps de pratique** : l'étape ajoute seulement le temps qui n'a pas déjà été compté par ses activités
  (cartes, exercices, conversation), pour éviter le double comptage.

**Adaptation aux erreurs** : un exercice raté crée une `user_mistake` (source EXERCISE). `ExerciseSelector` fait revenir
les exercices et thèmes ratés dans les leçons suivantes, jusqu'à ce qu'une bonne réponse résolve l'erreur.

## Voix et prononciation (phase 6)
- **`SpeechEngine`** (`core/speech`) est l'interface ; `AndroidSpeechEngine` en est l'implémentation.
  - Sur Android 13 et plus, la capture se fait par `AudioRecord` (PCM 16 kHz) avec arrêt automatique après 1,2 s de silence.
    Le WAV est conservé pour la réécoute, puis transcrit par le service vocal d'Android à partir du fichier (`EXTRA_AUDIO_SOURCE`).
  - Avant Android 13, la reconnaissance se fait en direct, sans réécoute.
  - La langue est `en-CA`, avec traitement sur l'appareil privilégié (`EXTRA_PREFER_OFFLINE`).
- **`PronunciationAnalyzer`** (`core/pedagogy`, pur) aligne la phrase cible et la transcription par distance d'édition.
  Il garde la meilleure hypothèse du moteur et classe chaque mot (reconnu, compris autrement, non reconnu).
- **`AudioAnalyzer`** (pur) détecte la parole par l'énergie, avec un seuil adapté au bruit de fond.
  Il en tire la durée de parole, le débit (mots par minute) et les pauses de plus de 400 ms.
- **Trois mesures distinctes**, jamais converties en niveau CECRL :
  1. l'intelligibilité, c'est-à-dire la part des mots reconnus par le moteur ;
  2. la fluidité (débit et pauses) ;
  3. les mots à retravailler, avec des conseils sur les sons difficiles.
  Le moteur Android ne fournit pas de score par phonème : l'application ne prétend donc pas mesurer l'accent.
- **Consentement explicite avant le premier enregistrement.** Sans consentement, l'audio est supprimé aussitôt et seules les mesures sont gardées.
  La dictée de la conversation vocale ne conserve aucun audio.
- **Lecture des réponses du professeur** : vitesse 0,8 aux niveaux A, 0,9 en B1, 1,0 au-delà ; bouton « Répéter plus lentement ».

## Compréhension orale et suivi (phases 7 et 9)
- **Dialogues** : stockés dans `listening_exercise`. Les choix de réponse sont mélangés au chargement, de façon déterministe par code d'exercice.
- **Résultats** : écoute (type `LISTENING`) et évaluations hebdomadaires (type `WEEKLY`) sont rangées dans la table `assessment`, ce qui évite une migration.
- **Progression d'écoute** : `ListeningProgression` (pur) fixe le niveau à partir du niveau de travail et des 3 derniers scores, puis va du plus lent au plus rapide.
- **Rapports** : `ReportBuilder` (pur) construit le bilan d'une période et sa comparaison avec la période précédente ; `ReportRepository` l'alimente.

## Professeur IA
`TutorGateway` est le point d'entrée unique :
1. sans serveur configuré, sans consentement ou au-delà de la limite locale (20 requêtes/min) → professeur **hors ligne** scripté ;
2. sinon `BackendAiProvider` (Retrofit) appelle le backend, qui détient la clé du fournisseur ;
3. une erreur réseau, 429, 402 ou 5xx bascule automatiquement sur le hors ligne, avec un message clair dans l'interface.

Changer de fournisseur IA = implémenter `ConversationalAiProvider` côté app, ou `LlmClient` côté serveur, sans toucher à l'UI.
Le serveur de référence (`backend/`) appelle Claude par le SDK Java officiel : voir docs/BACKEND.md.
Contexte minimal envoyé : mode, niveau, consigne de scénario, 5 erreurs récurrentes, 12 derniers messages.
Ni nom, ni courriel, ni identifiant. Corrections : accumulées et présentées en **bilan** (automatique dès 3), pas à chaque message.

## Sécurité et confidentialité (Loi 25, LPRPDE)
- Base chiffrée SQLCipher ; phrase secrète aléatoire de 256 bits, chiffrée par une clé AES-GCM de l'Android Keystore.
- Aucune sauvegarde infonuagique ni transfert d'appareil (`data_extraction_rules`) ; trafic en clair interdit ; backend HTTPS obligatoire.
- Consentements séparés, tous désactivés par défaut : IA en ligne, enregistrement vocal, entraînement de modèles (`allow_training` toujours transmis).
- Export JSON complet, suppression des conversations, suppression des enregistrements audio.
- Journalisation HTTP en debug seulement, sans contenu.

## Tests (128)
| Module | Tests | Ce qui est vérifié |
|---|---|---|
| core/pedagogy | 37 | SM-2, séances, plan de 12 semaines, sélection d'exercices, prononciation et audio, progression d'écoute, rapports |
| core/evaluation | 11 | Test de positionnement : banque, seuils, hasard, plafonnement, aucun niveau global |
| core/database | 9 | Requêtes Room, migrations v1 → v2 → v3 |
| core/data | 24 | Dépôts, chargement du contenu, intégration avec le serveur simulé, leçons, écoute, rapports, confidentialité |
| core/ai · notifications · datastore | 9 | Client du serveur, repli hors ligne, rappels, préférences |
| app | 25 | Parcours de bout en bout (Hilt et Robolectric), formats d'écran, mode sombre, grands caractères, captures |
| backend | 13 | Requête Claude, erreurs, authentification, quotas, routes |
