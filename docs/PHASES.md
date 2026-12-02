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

## Ce qui reste (signalé dans l'app par un encart « En développement — phase N »)
- ⏳ **Phase 3** : génération du plan personnalisé, cours guidé avec minuterie, reprise d'un cours interrompu, `LessonProgress`.
- 🟡 **Phase 4** :
  - vocabulaire ✅ ;
  - exercices de grammaire interactifs ✅ (44 exercices : choix multiple, phrase à corriger, remise en ordre) ;
  - à faire ⏳ : bibliothèque élargie (C1), listes de vocabulaire personnalisées créées par l'utilisateur, ajout de mots.
- ⏳ **Phase 7** : bibliothèque audio originale (3 vitesses, plusieurs accents) et questions.
- 🟡 **Phase 8** : 31 termes financiers et 5 scénarios ✅ ; évaluation des simulations ✅ (phase 5) ; expressions et scénarios supplémentaires ⏳.
- 🟡 **Phase 9** : statistiques et graphiques ✅ ; évaluation hebdomadaire et rapport mensuel ⏳.
- ⏳ **Phase 10** : tests instrumentés sur appareil réel, profilage, signature finale.

## Limites connues
- Aucun émulateur dans l'environnement de build : l'interface est testée avec Robolectric (JVM), pas sur un appareil physique.
  La build release minifiée (R8) compile, mais elle n'a pas été exécutée ; un essai sur téléphone est recommandé avant publication.
- Sans backend configuré, le professeur est scripté : il ne corrige pas et ne comprend pas vos réponses (l'app l'indique).
- APK debug de 41 Mo (bibliothèques natives SQLCipher pour 4 architectures) ; l'AAB release fait 14 Mo, et Play Store ne livre que l'architecture du téléphone.
