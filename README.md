# English Coach AI

Application Android native de formation à l'anglais pour un professionnel francophone du financement hypothécaire au Québec.
Interface en français, apprentissage en anglais, fonctionnement hors ligne, professeur IA via un backend sécurisé.

| Document | Contenu |
|---|---|
| [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md) | Modules, couches, données, sécurité, décisions |
| [docs/API.md](docs/API.md) | Contrat du serveur IA (aucune clé dans l'APK) |
| [docs/BACKEND.md](docs/BACKEND.md) | Déployer le serveur IA (Cloud Run), coûts, sécurité |
| [docs/SETUP.md](docs/SETUP.md) | Compiler, tester, installer, signer |
| [docs/PHASES.md](docs/PHASES.md) | État d'avancement réel par phase |

```bash
./gradlew test            # 114 tests automatisés (application + serveur)
./gradlew assembleDebug   # APK installable : app/build/outputs/apk/debug/app-debug.apk
./gradlew bundleRelease   # AAB : app/build/outputs/bundle/release/app-release.aab
```
