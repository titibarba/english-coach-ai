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
core/pedagogy      (JVM)  Logique pédagogique pure : SM-2, générateur de séance, trame 12 semaines, régularité
core/common               Dispatchers, portée applicative, horloge injectable
core/designsystem         Thème clair/sombre, composants, graphique, synthèse vocale de l'appareil
core/database             Room chiffré (SQLCipher), 19 tables, DAO, migrations, gestion de clé Keystore
core/datastore            Préférences et consentements
core/ai                   Abstraction IA : fournisseur backend, fournisseur hors ligne, limiteur, suivi d'usage
core/data                 Dépôts (seule API vue par l'UI), contenu initial, confidentialité (export/suppression)
core/notifications        Rappel quotidien WorkManager, report « Plus tard »

feature/*                 Un module par domaine d'écran : dashboard, program, lesson, tutor (+ vocal),
                          pronunciation, listening, grammar, vocabulary, finance, simulation, history,
                          progress, settings
```

Règles de dépendance :
`feature → core:data / designsystem / model` ; jamais `feature → feature` ni `feature → database`.
L'app compose les écrans et fournit les callbacks de navigation. `core:pedagogy` et `core:model` n'ont aucune
dépendance Android et sont testés en JVM pur.

Correspondance avec les séparations demandées : UI = `feature/*` + `designsystem` ; logique pédagogique = `pedagogy` ;
utilisateurs = `UserRepository` ; moteur d'évaluation = `pedagogy` (module `evaluation` prévu en phase 2) ;
vocabulaire = `VocabularyRepository` + SM-2 ; conversation vocale = `feature/tutor` (+ `core/speech` en phase 6) ;
IA = `core/ai` ; stockage = `database` + `datastore`.

## Flux de données
`Écran Compose ← StateFlow ← ViewModel (Hilt) ← Dépôt (core:data) ← DAO Room / DataStore / TutorGateway`

Les écrans observent des `Flow` Room : toute écriture (révision, conversation) met à jour le tableau de bord
et les statistiques sans rafraîchissement manuel.

## Base de données (version 1, schéma exporté dans `core/database/schemas`)
Les 17 entités demandées, plus 2 tables pour les listes de vocabulaire personnalisées :

| Table | Rôle |
|---|---|
| user_profile | Profil (objectif quotidien, jours/semaine) |
| language_level | Niveau CECRL **par compétence**, historisé, lié à l'évaluation source |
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
Migrations : `Migrations.ALL` ; règle du projet, pas de migration destructive, et chaque montée de version
s'accompagne d'un test de migration.

Contenu initial (`core/data/src/main/assets/seed`) : 51 entrées de vocabulaire (31 finance, 10 professionnel,
10 quotidien), 5 scénarios, 22 exercices de grammaire. Le chargement est idempotent et n'écrase jamais la progression.

## Professeur IA
`TutorGateway` est le point d'entrée unique :
1. sans serveur configuré, sans consentement ou au-delà de la limite locale (20 requêtes/min) → professeur **hors ligne** scripté ;
2. sinon `BackendAiProvider` (Retrofit) appelle le backend, qui détient la clé du fournisseur ;
3. une erreur réseau, 429, 402 ou 5xx bascule automatiquement sur le hors ligne, avec un message clair dans l'interface.

Changer de fournisseur IA = implémenter `ConversationalAiProvider` (ou changer le backend) sans toucher à l'UI.
Contexte minimal envoyé : mode, niveau, consigne de scénario, 5 erreurs récurrentes, 12 derniers messages.
Ni nom, ni courriel, ni identifiant. Corrections : accumulées et présentées en **bilan** (automatique dès 3), pas à chaque message.

## Sécurité et confidentialité (Loi 25, LPRPDE)
- Base chiffrée SQLCipher ; phrase secrète aléatoire de 256 bits, chiffrée par une clé AES-GCM de l'Android Keystore.
- Aucune sauvegarde infonuagique ni transfert d'appareil (`data_extraction_rules`) ; trafic en clair interdit ; backend HTTPS obligatoire.
- Consentements séparés, tous désactivés par défaut : IA en ligne, enregistrement vocal, entraînement de modèles (`allow_training` toujours transmis).
- Export JSON complet, suppression des conversations, suppression des enregistrements audio.
- Journalisation HTTP en debug seulement, sans contenu.

## Tests (46)
pedagogy 15 (SM-2, séances, régularité) · database 6 · datastore 1 · ai 5 (backend simulé MockWebServer, erreurs, hors ligne,
limiteur) · data 6 (contenu, révisions, conversation hors ligne, HTTPS, export/suppression) · notifications 3 ·
app 10 (navigation de bout en bout avec Hilt, 4 formats d'écran dont tablette paysage et mode sombre, avec captures).
