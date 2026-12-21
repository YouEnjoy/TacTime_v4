# Rapport de validation — TacTime 1.3.0

Dernière mise à jour : 9 décembre 2026. Rédigé pour dire **exactement** ce qui a été fait, vérifié et non vérifié.

## 1. Ce qui est vérifié (exécuté réellement)

**A. 40 tests unitaires de la logique métier pure** (`app/src/test/java/fr/tactime/DomainTests.kt`), compilés avec kotlinc 2.0.21 et exécutés
sur JVM avec un mini-lanceur JUnit : **40 réussis, 0 échec** (journal : `docs/tests-domaine-execution.txt`). Ils couvrent :
- chrono : démarrage/pause/reprise par référence monotone (simulation d'un écran éteint 10 min), exactitude des tours et cumuls, tour ignoré hors marche, tour final, réancrage après redémarrage, absence de dérive ;
- tours : écart vs précédent croissant **et** décroissant, meilleur/plus lent/moyenne, amplitude, tour en cours en avance/en retard sur le précédent, écart vs meilleur, cumul jamais régressif, sérialisation ;
- formats d'affichage ; minuteur (pause, reprise, ajout de temps, échéance après redémarrage) ; saisie du clavier (valeurs incohérentes refusées, 6 chiffres max) ;
- intervalles : total 7:45 de la maquette, séquence sans trou, phases à 0 s ignorées, positionnement par l'horloge (y compris après un saut de plusieurs minutes), pyramide, EMOM, bascule « personnalisé », aperçu de la phase suivante, événements sonores ordonnés ; **setup EMOM** (durée = tours × intervalle, E2MOM, travail continu, effort borné à l'intervalle, durées totales, exercices alternés en boucle, codec, normalisation, titres) ; préréglages.

**B. Compilation réelle du code non-Compose** (y compris `LiveNotifications`, `LiveActionReceiver`, `IntervalService` mis à jour) : `TacTimeApp`, `domain/`, `core/`, `alarm/`, `interval/` et `data/` ont été compilés avec kotlinc contre la
**vraie `android.jar` (API 34)** et la vraie bibliothèque de coroutines, **sans aucune erreur**. Seules quelques classes AndroidX (NotificationCompat, ServiceCompat,
ContextCompat, annotations Room, API DataStore) ont été remplacées par de petites doublures reproduisant leurs signatures : une signature réelle différente de la doublure
ne serait pas détectée. Cela valide les appels aux API Android (AlarmManager, MediaPlayer, ToneGenerator, Vibrator, PowerManager, SharedPreferences…) et la cohérence interne des contrôleurs/services.

**C. Contrôles statiques de la couche UI** : accolades/parenthèses équilibrées sur tous les fichiers `ui/` et `MainActivity.kt` ; aucune erreur de grammaire Kotlin.
Le dépôt GitHub fourni portait déjà la correction `@OptIn(ExperimentalTextApi::class)` (Theme.kt), preuve qu'une compilation Compose a eu lieu en CI avant cette version.

## 2. Ce qui n'est PAS vérifié

| Élément | Statut |
|---|---|
| Compilation de la couche Compose (`ui/`) et de `MainActivity` | **Non faite ici** (bibliothèques Compose indisponibles). Les nouveautés v1.1 n'utilisent que des API déjà employées ailleurs dans le projet. |
| Assemblage Gradle, APK, installation | **Non fait ici** → GitHub Actions |
| Tests sur Galaxy A35 5G (alarmes, veille, Samsung, appels, batterie) | **Non fait** → `CHECKLIST_TESTS_A35.md` |
| Comparaison visuelle aux maquettes, rendu des nouveautés (flash, pastilles, histogramme, setup EMOM, fonds 7-10, nouvelle icône) | **Non faite** (les recadrages des fonds et le rendu de l'icône ont été contrôlés à l'œil sur des aperçus générés, pas dans l'appli) |
| Notifications en direct (chronomètre/minuteur système, boutons d'action, comportement Samsung One UI) | **Non vérifiées sur appareil** ; le code compile contre l'API Android 34 |
| Rendu réel du nouveau système de boutons / lisibilité sur les fonds | **Non vérifié** : seul un aperçu dessiné à partir de la palette a été contrôlé (`docs/apercu-conception-v1.3.jpg`, ce n'est pas une capture). Le contraste du texte blanc sur le bouton principal a été **calculé** (≥ 4,89:1 sur les 12 thèmes). |
| Fuites mémoire, performances, absence de crash | **Non vérifiés** |
| Persistance Room/DataStore, export CSV | Écrits, non exécutés |

## 3. Fonctionnalités implémentées (dans le code)

Chrono (start/pause/reprise/reset, tours, tableau, statistiques, 8 réglages de tours, centièmes, touches de volume, clic, vibrations, écran allumé, restauration après mort du processus et après redémarrage) ;
Minuteur (clavier validé, pastilles, préréglages, ajout de temps, pause/reprise, alarme AlarmManager + service + écran de fin, vibration, volume progressif) ;
Intervalles (6 formats + personnalisé, préparation/effort/repos, couleurs, progression, pause, arrêt, service avec WakeLock, bips et vibrations) ;
Historique Room (3 catégories, filtres, détail, suppressions confirmées, export CSV) ; Paramètres persistés (DataStore, chacun branché à un effet) ; 8 thèmes (6 fonds + 2 couleurs) ; navigation à 4 rubriques avec état conservé.

## 4. Limitations connues

- **Arrêt forcé / balayage depuis une appli bloquée** : Android annule les alarmes et arrête les services. Un minuteur en cours ne sonnera pas après un « Forcer l'arrêt ».
- **Mort du processus pendant une séance d'intervalles** : depuis la 1.3.1 la séance est restaurée (voir §5) et son service relancé quand l'appli repasse au premier plan ; tant que l'appli n'est pas rouverte, les bips s'arrêtent. Un « Forcer l'arrêt » annule tout.
- **Redémarrage du téléphone** : la référence monotone repart de zéro ; le chrono est alors **estimé** via l'horloge murale (signalé à l'écran) ; le minuteur est reprogrammé sur son échéance murale (si l'échéance est passée pendant l'arrêt : notification, pas de sonnerie — Android 15 interdit ce lancement audio au démarrage).
- Changement manuel de l'heure du téléphone pendant un minuteur : l'alarme murale peut être décalée ; le code la reprogramme sur l'échéance monotone si elle arrive trop tôt, pas si elle arrive trop tard.
- Économie d'énergie Samsung : à configurer (voir README). Aucune garantie sans tests sur appareil.
- Écran de fin plein écran sur écran verrouillé : sur Android 14+, l'autorisation « plein écran » peut devoir être accordée manuellement pour une appli installée hors Play Store.
- Fonds photo moins définis que l'écran (≈ 760×950 px). Portrait uniquement.
- Pas de renommage des séances ; pas de choix de sonnerie (alarme système par défaut).
- Fichiers non fournis : `gradle-wrapper.jar` (binaire non générable ici), APK, keystore.
- Interprétations des maquettes : voir `INTERPRETATIONS.md`.


## 5. Ajout v1.3.1 (statut)

Modifications écrites **sans compilation ni exécution** (ni Gradle, ni kotlinc, ni appareil dans l'environnement de travail) : persistance/restauration
de la séance d'intervalles, focus audio + `prepareAsync`, `TIME_SET`, canal `timer_missed_v2`, `Migrations`, descriptions d'accessibilité,
cache de `ToneGenerator`. Les 6 nouveaux tests (`IntervalRestoreTests`, `TimerTimeChangeTests`) n'ont pas été exécutés.
À valider par la CI GitHub (compilation + tests) puis sur le Galaxy A35 5G : tuer l'appli en pleine séance d'intervalles (balayage depuis les récents,
puis « Forcer l'arrêt » qui, lui, annule tout), la rouvrir et vérifier que la séance reprend au bon endroit avec son service/notification.
