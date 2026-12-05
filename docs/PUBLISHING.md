# Publier sur Google Play

1. **Clé de téléversement** : `keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000`.
   Créez `keystore.properties` (voir SETUP.md). Ne versionnez jamais ces fichiers : `.gitignore` les exclut déjà.
2. **Version** : incrémentez `versionCode` et `versionName` dans `app/build.gradle.kts`.
3. **AAB signé** : `./gradlew bundleRelease` produit `app/build/outputs/bundle/release/app-release.aab`.
4. **Play Console**, dans l'ordre :
   - créez l'application (langue par défaut : français, Canada) et activez la signature d'application par Google Play ;
   - **Politique de confidentialité** : publiez `docs/PRIVACY.md` sur une page web publique (par exemple GitHub Pages) et donnez son adresse ;
   - **Sécurité des données** : réponses ci-dessous ;
   - **Autorisations sensibles** : `RECORD_AUDIO` sert aux exercices de prononciation et à la conversation vocale, et n'est demandée qu'au premier usage, après consentement ;
   - classification du contenu, public cible (adultes), puis **test interne** avant la production.

## Réponses suggérées pour « Sécurité des données »
| Question | Réponse |
|---|---|
| Données collectées | Messages dans l'application (seulement si le professeur IA en ligne est activé). L'audio reste sur l'appareil. |
| Partage avec des tiers | Messages transmis à votre serveur IA, puis au fournisseur du modèle, pour fournir la fonctionnalité |
| Chiffrement en transit | Oui (HTTPS obligatoire, trafic en clair interdit) |
| Suppression à la demande | Oui (dans l'application) |
| Usage publicitaire ou analytique | Non |

Vérifiez ces réponses selon votre configuration réelle (hébergement du serveur, fournisseur) avant de les soumettre.
