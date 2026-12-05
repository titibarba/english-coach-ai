# État d'avancement

Légende : ✅ implémenté et testé · 🟡 partiel · ⏳ à faire

## Phase 1 — Architecture, navigation, interface ✅
- ✅ Projet multi-modules (24 modules) avec convention plugins ; compile sans erreur (debug, release R8, AAB).
- ✅ Les 14 écrans demandés, plus l'accueil Pratique et l'écran de révision ; navigation typée ; barre (téléphone) ou rail (tablette).
- ✅ Thème clair, sombre ou système ; interface en français ; vérifiée sur petit téléphone, téléphone, tablette paysage et mode sombre.
- ✅ Base Room chiffrée (19 tables, schéma v1 exporté), DataStore, Hilt, WorkManager.
- ✅ Livré en avance sur les phases suivantes, car c'est la fondation :
  - vocabulaire avec SM-2 réel (révision, recherche, filtres, audio TTS, liste Finance) ;
  - professeur texte avec bascule hors ligne et historique ;
  - tableau de bord et progression branchés sur les données (graphiques 7/30/90/365 j) ;
  - rappels quotidiens et report d'une heure ;
  - export et suppression des données, consentements.

## Phase 2 — Profil utilisateur et test de positionnement ✅
- ✅ Accueil au premier lancement, en 5 étapes : bienvenue, profil, objectifs, consentements, présentation du test. L'état est conservé si l'app est interrompue.
- ✅ Test de positionnement sur 8 compétences évaluées séparément (voir ARCHITECTURE.md), sans niveau global tiré d'un test écrit.
- ✅ Profil détaillé par compétence, avec sa méthode ; lacunes identifiées ; plan personnalisé créé (priorités, niveau de travail, grammaire à revoir).
- ✅ Priorités visibles dans « Mon programme » ; le professeur IA reçoit le niveau de travail.
- ✅ Réévaluation : carte sur le tableau de bord après 28 jours, bouton dans Progression, historique des évaluations.
- ✅ Base de données v2 avec migration testée.
- Limites honnêtes :
  - l'expression orale, la prononciation et la fluidité restent auto-évaluées jusqu'à la phase 6 ;
  - l'expression écrite est auto-évaluée, et son échantillon sera noté par l'IA en phase 5 ;
  - la compréhension orale exige une voix anglaise installée sur le téléphone (sinon « Non évalué ») ;
  - un test interrompu ne reprend pas : il faut le recommencer (choix délibéré, pour ne pas fausser le chronométrage).

## Phase 3 — Moteur pédagogique et programme de 12 semaines ✅
- ✅ Génération des leçons quotidiennes (60 pour 5 jours/semaine), personnalisées selon le test.
- ✅ Régénération après réévaluation, à partir de la semaine atteinte ; prolongation de 4 semaines ciblées.
- ✅ Cours guidé de 10, 15, 30 ou 45 min, avec contenu réel à chaque étape : cartes SM-2, conversation avec le professeur,
  exercices de grammaire, mise en situation professionnelle, bilan avec les erreurs récurrentes.
- ✅ Minuterie indicative, reprise d'un cours interrompu, enregistrement automatique (étapes, temps, score, leçons terminées).
- ✅ « Mon programme » affiche le vrai plan : état de chaque leçon, ouverture de n'importe quelle leçon.
- ✅ Le tableau de bord affiche la leçon suivante, ou « Reprendre le cours » si une leçon est en cours.
- ✅ Les erreurs de grammaire reviennent dans les exercices futurs jusqu'à leur résolution.
- Limites honnêtes :
  - les étapes de conversation s'appuient sur le professeur, scripté hors ligne tant que le serveur IA n'existe pas (phase 5) ;
  - l'étape est validée par l'utilisateur, pas par une analyse de ses réponses ;
  - pas de notion de retard : la leçon suivante est toujours la prochaine non terminée, quelle que soit la date (choix volontaire, pour ne pas culpabiliser).

## Phase 5 — Professeur IA conversationnel ✅
- ✅ Serveur sécurisé (`backend/`, Kotlin + Ktor, SDK Java d'Anthropic) :
  - modèle `claude-opus-5-5`, réponses JSON garanties par un schéma, consignes pédagogiques mises en cache ;
  - repli côté serveur en cas de refus, codes d'accès, limite par minute et budget quotidien par code ;
  - aucune conversation stockée ni journalisée ; Dockerfile et guide Cloud Run.
- ✅ Professeur réel dans l'application, une question à la fois, adapté au niveau de travail. Il tient les rôles des simulations
  et reçoit les erreurs récurrentes. Ses corrections sont regroupées en bilan et alimentent l'historique.
- ✅ « Évaluer » en fin de séance : 6 critères notés de 1 à 5, « Non évalué » faute d'éléments, points forts et points à travailler, évaluation conservée.
- ✅ Courriel du test de positionnement noté par l'IA ; le niveau remplace l'auto-évaluation (méthode « Évalué par l'IA »).
- ✅ Code d'accès chiffré par l'Android Keystore, bouton « Tester la connexion », message clair pour chaque erreur.
  Repli hors ligne pour la conversation, jamais pour les évaluations.
- Limites honnêtes :
  - testé uniquement contre un serveur simulé : aucun appel réel à Claude n'a été fait dans l'environnement de développement (pas de clé) ;
  - la qualité réelle des corrections et le respect des consignes restent à vérifier après le déploiement ;
  - l'évaluation porte sur les messages écrits (la voix arrive en phase 6).

## Phase 6 — Reconnaissance vocale et prononciation ✅ (vérification sur appareil réel requise)
- ✅ Huit exercices de sons difficiles pour les francophones, chacun avec trois phrases.
  On peut écouter le modèle à vitesse normale ou lente, s'enregistrer et réécouter sa voix (Android 13 et plus).
- ✅ Résultat mot par mot : reconnu, compris autrement (« think » compris comme « sink »), non reconnu.
  S'y ajoutent l'intelligibilité, le débit, le nombre de pauses et des conseils ciblés.
  Les mots non reconnus alimentent l'historique des erreurs (catégorie Prononciation).
- ✅ Conversation vocale avec le professeur : dictée en direct, réponses lues à une vitesse adaptée au niveau, « Répéter plus lentement ».
- ✅ Indicateurs vocaux dans Progression (moyennes des 30 dernières lectures).
- ✅ Consentement explicite avant d'enregistrer ; audio supprimable dans Paramètres ; base v3 avec migration testée.
- Limites honnêtes :
  - **non testé sur un téléphone** : le micro, le service de reconnaissance d'Android et la lecture audio ne peuvent pas tourner dans l'environnement de développement.
    Les tests utilisent un moteur simulé qui produit de vrais fichiers WAV ; la logique d'analyse, elle, est entièrement testée ;
  - la reconnaissance à partir du fichier (Android 13 et plus) dépend du service vocal installé.
    S'il ne la prend pas en charge, l'app affiche une erreur claire (pas encore de bascule automatique vers le mode direct) ;
  - l'expression orale, la prononciation et la fluidité restent auto-évaluées dans le profil CECRL : les mesures vocales sont affichées à part ;
  - un test d'interface vocal a échoué de façon intermittente (environ 1 exécution sur 20, non reproduit ensuite).
    Une situation de concurrence réelle a été corrigée (message dicté avant la création de la séance) et les délais d'attente des tests ont été allongés.

## Phase 7 — Compréhension orale ✅
- ✅ 12 dialogues originaux couvrant tous ces critères :
  - niveaux A2, B1, B2 et C1 ;
  - vitesses lente, normale et rapide ;
  - accents canadien, américain, britannique et australien ;
  - contextes du quotidien, du travail et de la finance.
- ✅ Lecture à deux voix par la synthèse vocale de l'appareil, réécoute illimitée, 3 questions, correction, transcription après réponse.
- ✅ Progression automatique : le niveau s'ajuste selon les 3 derniers résultats, du plus lent au plus rapide.
- Limite : l'accent dépend des voix installées sur le téléphone (voix canadienne utilisée sinon, avec un message).

## Phase 4 (fin) et phase 8 (fin) ✅
- ✅ Listes de vocabulaire personnelles, mots ajoutés par l'apprenant, révision par liste.
- ✅ 18 expressions du secteur hypothécaire (lock in a rate, break a mortgage, HELOC…).
- ✅ 3 scénarios avancés (objections, refinancement, comité de crédit), intégrés aux semaines 10 à 12.

## Phase 9 — Suivi de la progression ✅
- ✅ Évaluation hebdomadaire de 8 questions (vocabulaire déjà vu, grammaire ciblée), proposée sur le tableau de bord.
- ✅ Bilan hebdomadaire et rapport mensuel, comparés à la période précédente et partageables en texte.
- ✅ Courbes de progression en conversation (notes de l'IA) et en compréhension orale.

## Phase 10 — Qualité et livraison ✅
- ✅ Lint Android : 0 erreur sur les 25 modules. Les avertissements restants sont des mises à jour de versions de dépendances disponibles.
- ✅ Accessibilité : écrans vérifiés en police à 150 %.
  - Les rangées de puces passent à la ligne.
  - La barre de navigation n'affiche plus que le libellé de l'onglet actif, avec une description vocale pour les autres.
- ✅ Bascule de la reconnaissance vocale en mode direct si le service ne prend pas en charge les fichiers.
- ✅ Intégration continue GitHub Actions : tests, lint, APK et AAB ; documents PRIVACY.md et PUBLISHING.md.

## Limites connues et suites possibles
- **Aucun test sur un téléphone réel dans l'environnement de développement.** Micro, reconnaissance vocale, voix de synthèse,
  notifications et build release minifié (R8) sont à vérifier sur votre appareil.
- **Le professeur IA n'a jamais été appelé pour de vrai** (pas de clé ici) : qualité des réponses à valider après le déploiement du serveur.
- **Profil CECRL** : l'expression orale, la prononciation et la fluidité restent auto-évaluées ; les mesures vocales sont présentées à part.
- **Grammaire** : pas d'exercices générés par l'IA à partir de vos erreurs ; la bibliothèque est fixe (44 exercices).
- **Publication** : la signature de release (clé de téléversement) reste à créer par vous (voir PUBLISHING.md).
