# English Coach AI

![Android CI](https://github.com/titibarba/english-coach-ai/actions/workflows/android.yml/badge.svg)

Application Android native pour apprendre l'anglais au quotidien. Elle est pensée pour un professionnel francophone du financement hypothécaire au Québec.
L'interface est en français et l'apprentissage se fait en anglais. Les leçons fonctionnent hors ligne, et un professeur IA est disponible via un serveur sécurisé.

## Télécharger
**[Télécharger l'APK (dernière version)](https://github.com/titibarba/english-coach-ai/releases/latest/download/EnglishCoachAI.apk)**
Android 8 ou plus récent. Ouvrez le fichier sur le téléphone et autorisez l'installation si Android le demande.

## Fonctionnalités
- **Accueil et test de positionnement** : 8 compétences évaluées séparément ; jamais de niveau global tiré d'un test écrit, jamais de surévaluation.
- **Programme de 12 semaines** généré selon vos résultats : il reprend où vous en êtes après une réévaluation et se prolonge sur demande.
- **Cours guidé de 10, 15, 30 ou 45 min** : vocabulaire, conversation, grammaire, mise en situation, bilan ; reprise d'un cours interrompu.
- **Professeur IA** (Claude, via `backend/`) :
  - conversation écrite ou vocale, une question à la fois ;
  - corrections regroupées en bilan, en français ;
  - 8 simulations professionnelles et évaluation de fin de séance.
- **Vocabulaire** : 69 entrées (43 finance, 16 professionnel, 10 quotidien) ; répétition espacée SM-2, listes personnelles, mots ajoutés par l'apprenant.
- **Grammaire** : 44 exercices interactifs ; les erreurs reviennent jusqu'à leur résolution.
- **Prononciation** : 8 sons difficiles pour les francophones, résultat mot par mot, intelligibilité, débit, pauses, réécoute de sa voix.
- **Compréhension orale** : 12 dialogues originaux (A2 à C1, 3 vitesses, 4 accents) avec progression automatique.
- **Suivi** :
  - tableau de bord ;
  - graphiques sur 7, 30 et 90 jours, et sur un an ;
  - évaluation hebdomadaire, rapport mensuel partageable, rappels quotidiens bienveillants.
- **Confidentialité** :
  - base chiffrée (SQLCipher et Android Keystore), sans sauvegarde infonuagique ;
  - consentements explicites, export et suppression des données.

## Documentation
| Document | Contenu |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modules, couches, données, moteurs pédagogiques |
| [docs/API.md](docs/API.md) | Contrat du serveur IA |
| [docs/BACKEND.md](docs/BACKEND.md) | Déployer le serveur IA (Cloud Run), coûts, sécurité |
| [docs/SETUP.md](docs/SETUP.md) | Compiler, tester, installer, signer |
| [docs/PUBLISHING.md](docs/PUBLISHING.md) | Publier sur Google Play |
| [docs/PRIVACY.md](docs/PRIVACY.md) | Politique de confidentialité |
| [docs/PHASES.md](docs/PHASES.md) | Avancement réel et limites connues |

## Compiler
```bash
./gradlew test            # tests automatisés (application et serveur)
./gradlew lintDebug       # analyse statique
./gradlew assembleDebug   # APK installable : app/build/outputs/apk/debug/app-debug.apk
./gradlew bundleRelease   # AAB pour Google Play (signature : docs/SETUP.md)
```
À chaque envoi sur `main`, GitHub Actions lance les tests et lint, puis publie l'APK dans les artefacts du workflow.
