`````
# Contexte Projet : Déclic (Compagnon TDAH Android)

## Stack technique imposée
- Langage : Kotlin (100 %)
- UI : Jetpack Compose + Material Design 3 (écrans issus des maquettes Stitch)
- Navigation : Navigation Compose (type-safe routes)
- Persistance : Room (avec KSP, 100 % offline-first) + Jetpack DataStore (préférences)
- Widgets : Jetpack Glance (AppWidget)
- Asynchrone : Kotlin Coroutines + StateFlow
- Architecture : MVVM + Clean-lite (data / domain / ui) avec Injection de dépendances manuelle (`AppContainer`) pour garder un build Gradle rapide et sans erreurs KAPT/Hilt.
- Audio : ExoPlayer (Media3) ou Android MediaPlayer en boucle fluide pour le bruit brun local.

## Règles métier TDAH non-négociables (NE JAMAIS VIOLER)
1. Zéro compte obligatoire, zéro réseau requis, zéro SDK de tracking ou de pub.
2. Zéro état « En retard » en rouge : les tâches non terminées de la veille déclenchent le flux "Réveil Bienveillant".
3. Vue Tunnel : l'écran d'accueil limite strictement l'affichage actif à 3 tâches maximum (`MAX_DAILY_PRIORITIES = 3`).
4. Aucune série punitive : le compteur de victoires est strictement incrémental et ne retombe jamais à zéro.
5. Toujours compiler (`./gradlew assembleDebug`) et exécuter les tests unitaires (`./gradlew testDebugUnitTest`) à la fin de chaque phase avant de passer à la suivante.
`````

## Vue d'ensemble des 7 phases de développement

| **Phase** | **Module codé** | **Complexité** | **Critère de validation (« Done »)** |
| --- | --- | --- | --- |
| **Phase 1** | Socle, Thème Stitch \& Base Room | Faible | L'app compile, navigue entre les 4 onglets et persiste une tâche test. |
| **Phase 2** | Vide-tête + Vue Tunnel + Voix | Moyenne | Capture en moins de 3 s, dictée vocale active, plafond strict à 3 priorités. |
| **Phase 3** | Moteur Brise-Paralysie | Moyenne | Découpage manuel + catalogue local pré-rempli + focus exclusif sur l'étape courante. |
| **Phase 4** | Temps Visible (Service + Audio) | Élevée | Chrono survit à la fermeture de l'app, notification live, bruit brun en boucle. |
| **Phase 5** | Routines Batterie + Zéro Dette | Moyenne | Changement de jour détecté, tri sans culpabilité, victoires cumulatives. |
| **Phase 6** | Widgets Glance, Alarmes \& Tuile | Élevée | Widgets interactifs sur l'écran d'accueil, actions directes dans la notification. |
| **Phase 7** | QA, Tests logique \& Export local | Faible | Tests unitaires verts, export/import JSON fonctionnel, onboarding permissions. |
