<div align="center">

<img src="icon.jpeg" alt="Logo Déclic" width="96" />

# Déclic

**Compagnon quotidien TDAH pour Android, 100 % hors-ligne et sans culpabilité.**

![Version](https://img.shields.io/badge/version-1.0.1-informational)
![Android](https://img.shields.io/badge/Android-8.0%2B%20(API%2026%2B)-3DDC84)
![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF)
![Offline](https://img.shields.io/badge/donn%C3%A9es-100%25%20locales-success)

</div>

Déclic aide à lancer une tâche, rendre le temps tangible et vider sa charge mentale sans surcharge cognitive. L'application repose sur des principes métier stricts : aucun compte requis, aucun accès réseau, aucun suivi publicitaire, aucun indicateur rouge « En retard » et aucune série punitive.

> [!IMPORTANT]
> **Philosophie TDAH intégrée**
> - **Vue Tunnel** : l'écran *Aujourd'hui* limite strictement l'affichage actif à 3 priorités maximum (`MAX_DAILY_PRIORITIES = 3`).
> - **Zéro dette** : les tâches inachevées de la veille passent par un tri doux (*Réveil Bienveillant*) au lieu de s'accumuler en retard.
> - **Victoires cumulatives** : le compteur ne retombe jamais à zéro.

## Fonctionnalités

- **Aujourd'hui (Vue Tunnel)** : affiche la priorité Hero et jusqu'à 2 priorités secondaires avec une frise de la journée (`DayTimelineCalculator`).
- **Vide-tête (Capture rapide)** : ajout en quelques secondes en texte ou par dictée vocale (`RECORD_AUDIO`).
- **Brise-Paralysie** : découpage d'une tâche en micro-étapes (manuel ou via le catalogue local `breakdown_templates.json`), avec focus sur l'étape courante. Valider la dernière micro-étape termine automatiquement la tâche.
- **Temps Visible (Focus)** : minuteur visuel en disque (`VisualDiskTimer`) exécuté dans un service au premier plan (`FocusTimerService`), notification persistante et boucle de **bruit brun** générée localement (`BrownNoisePlayer`).
- **Routines & traitement** : routines guidées adaptées à l'énergie disponible et suivi en 1 clic de la prise de traitement (`MedicationLogEntity`).
- **Intégrations Android** :
  - Widget **Focus actuel** (`CurrentFocusWidget`) : priorité Hero, chrono et actions rapides.
  - Widget **Capture rapide** (`QuickDumpWidget`) : ajout dans le Vide-tête et suivi de traitement depuis l'écran d'accueil.
  - Tuile de paramètres rapides **Déclic : + Idée** (`QuickCaptureTileService`) ouvrant une fenêtre transparente (`QuickCaptureActivity`).
  - Notifications et alarmes exactes (`ReminderScheduler`, `ReminderActionReceiver`) avec actions directes : *Fait*, *+10 min* ou *Renvoyer dans le Vide-tête*.
- **Sauvegarde locale** : export et import complet des données et préférences au format JSON via `BackupManager`.

## Architecture

Architecture **MVVM + Clean-lite** (`data` / `domain` / `ui`) avec injection de dépendances manuelle (`AppContainer`) pour garder des builds Gradle rapides et simples.

```text
app/src/main/java/com/declic/app/
├── data/         # Base Room (v1, KSP), DAOs, entités, DataStore, templates JSON et BackupManager
├── di/           # Conteneur d'injection manuelle (DefaultAppContainer)
├── domain/       # Cas d'usage : MorningReset, TaskBreakdown, DayTimelineCalculator
├── focus/        # Moteur de chrono, service premier plan, bruit brun et routines guidées
├── reminder/     # Planification d'alarmes exactes et actions de notification
├── tile/         # Tuile de paramètres rapides (QuickCaptureTileService)
├── widget/       # Widgets Jetpack Glance et synchronisation
└── ui/           # Écrans Jetpack Compose, ViewModels, thème Material 3 et navigation type-safe
```

### Stack technique

| Composant | Technologie |
| --- | --- |
| Langage | Kotlin `2.3.20` (JDK 17 cible, CI JDK 21) |
| UI & Navigation | Jetpack Compose (BOM `2026.12.00`), Material 3, Navigation Compose (routes type-safe) |
| Persistance | Room `2.8.5` (KSP, schémas exportés) + DataStore Preferences `1.3.0` |
| Widgets | Jetpack Glance `1.2.0` |
| Asynchrone & Sérialisation | Kotlin Coroutines `1.11.0`, `StateFlow`, `kotlinx-serialization-json` `1.11.0` |
| Tests | JUnit 4, `kotlinx-coroutines-test`, `androidx.room:room-testing` |
| SDK | `minSdk 26` (Android 8.0), `compileSdk 37`, `targetSdk 37` |

## Installation

### Télécharger l'APK

Les versions publiées sont générées automatiquement par le workflow GitHub Actions [`.github/workflows/release.yml`](.github/workflows/release.yml) à chaque tag `v*` (tests unitaires, lint et build). Récupérez le fichier `Declic-v*.apk` dans l'onglet **Releases** du dépôt.

### Compiler depuis les sources

#### Prérequis

- Android Studio compatible avec AGP `9.1.1` et le SDK Android 37 (ou CLI Gradle avec `ANDROID_HOME` configuré)
- JDK 17 ou 21

#### Commandes

```bash
git clone https://github.com/Tacosknight/D-clic.git
cd D-clic

# Exécuter les tests unitaires
./gradlew :app:testDebugUnitTest

# Vérifier Android Lint
./gradlew :app:lintDebug

# Générer l'APK de débogage
./gradlew :app:assembleDebug
```

L'APK généré se trouve dans `app/build/outputs/apk/debug/app-debug.apk`.

> [!NOTE]
> Les maquettes de référence et le design system utilisés pour concevoir l'interface sont archivés dans le dossier [`stitch_d_clic_adhd_daily_companion/`](stitch_d_clic_adhd_daily_companion/).

## Permissions Android

| Permission | Usage |
| --- | --- |
| `RECORD_AUDIO` | Dictée vocale optionnelle dans le Vide-tête |
| `POST_NOTIFICATIONS` | Notification live du chrono et rappels |
| `SCHEDULE_EXACT_ALARM` | Rappels déclenchés à l'heure exacte |
| `FOREGROUND_SERVICE`, `*_MEDIA_PLAYBACK`, `*_SPECIAL_USE` | Maintien du chrono et du bruit brun lorsque l'application est en arrière-plan |
| `VIBRATE` | Retour haptique léger en fin de session |
