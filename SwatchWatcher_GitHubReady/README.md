# Swatch Watcher - GitHub Ready

Application Android de test pour surveiller les pages Swatch Royal Pop :
- LAN BA
- OCHO NEGRO
- Page Royal Pop
- Boutique Versailles 78
- Store Locator Swatch

L'application surveille uniquement les pages publiques Swatch et alerte en cas de changement visible.

## Installation depuis GitHub sans Android Studio

### 1. Dézipper le fichier

Il faut envoyer sur GitHub le contenu du dossier, pas le fichier ZIP.

À la racine du repository GitHub, tu dois voir directement :

```text
app/
.github/
build.gradle
settings.gradle
README.md
```

### 2. Créer un repository GitHub

- Crée un nouveau repository privé, par exemple `swatch-watcher-clean`
- Clique sur `Add file`
- Clique sur `Upload files`
- Glisse le contenu du dossier dézippé
- Clique sur `Commit changes`

### 3. Lancer la compilation APK

- Va dans l'onglet `Actions`
- Clique sur `Build Android APK`
- Clique sur `Run workflow`
- Attends que le build passe en vert

### 4. Télécharger l'APK

- Ouvre le run réussi
- Descends en bas de la page
- Télécharge l'artefact `SwatchWatcher-debug-apk`
- Dézippe l'artefact
- Tu récupères `app-debug.apk`

### 5. Installer sur le Pixel

- Transfère `app-debug.apk` sur le Pixel
- Ouvre le fichier depuis le téléphone
- Autorise l'installation depuis cette source
- Lance `Swatch Watcher`
- Autorise les notifications
- Appuie sur `START`

## Important

C'est une version de test debug. Android peut afficher un avertissement car l'application n'est pas signée Play Store.
