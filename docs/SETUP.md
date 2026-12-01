# Configuration et compilation

## Prérequis
JDK 17 ou plus, Android SDK (platform 35, build-tools 35), ou Android Studio Ladybug ou plus récent.
Créer `local.properties` avec `sdk.dir=/chemin/vers/Android/sdk` (Android Studio le crée automatiquement).

## Commandes
```bash
./gradlew test             # tous les tests (Robolectric télécharge ses jars Android au 1er lancement)
./gradlew assembleDebug    # app/build/outputs/apk/debug/app-debug.apk
./gradlew bundleRelease    # app/build/outputs/bundle/release/app-release.aab
```
Les captures d'écran générées par `ScreenSizeTest` se trouvent dans `app/build/screenshots/`.

## Installer sur votre téléphone
1. Copiez `app-debug.apk` sur le téléphone, ou utilisez `adb install app-debug.apk`.
2. Autorisez l'installation depuis cette source si Android le demande.
L'APK debug porte l'identifiant `com.englishcoachai.app.debug` et peut coexister avec une future version Play Store.

## Signature pour Google Play
```bash
keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```
Créez ensuite `keystore.properties` à la racine (ignoré par git) :
```
storeFile=upload.jks
storePassword=…
keyAlias=upload
keyPassword=…
```
`./gradlew bundleRelease` produit alors un AAB signé. **Conservez la clé et les mots de passe en lieu sûr.**

## Note réseau
`settings.gradle.kts` déclare le miroir Google de Maven Central avant `mavenCentral()` pour fiabiliser les téléchargements ; il peut être retiré.
