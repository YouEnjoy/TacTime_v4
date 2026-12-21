# TacTime — chronomètre, minuteur, intervalles, historiques (Android)

Application Android native (Kotlin, Jetpack Compose, Room, DataStore), 100 % hors ligne, sans compte, sans publicité,
sans traceur. Cible : Samsung Galaxy A35 5G (portrait). minSdk 26, targetSdk 35.

> **État de vérification (v1.3.0)** — voir `docs/RAPPORT_VALIDATION.md` pour le détail :
> - **Exécuté** : 40 tests unitaires de la logique métier (`domain/`), tous réussis.
> - **Compilé pour de vrai (hors Gradle)** : tout le code non-Compose (`domain/`, `core/`, `alarm/`, `interval/`, `data/`) contre la vraie API Android 34, sans erreur.
> - **Non vérifié ici** : la couche Compose (`ui/`), l'assemblage Gradle/APK, le rendu des fonds/icône et tout comportement sur appareil (notifications en direct, alarmes écran verrouillé, Samsung…).
> Seule une compilation sur GitHub Actions / Android Studio puis un essai sur le Galaxy A35 5G valident l'ensemble.

## Obtenir l'APK sans Android Studio (GitHub Actions)

1. Créez un dépôt GitHub **privé** et poussez-y tout le contenu de ce dossier (y compris `.github/`).
2. Onglet **Actions** → workflow **Build TacTime** → il se lance au push (ou « Run workflow »).
3. En fin d'exécution, téléchargez l'artefact **TacTime-APK** : `app-debug.apk` et `app-release*.apk`.
4. Le job exécute d'abord les tests unitaires ; **s'il échoue à la compilation, copiez-moi le journal** et je corrige.

**Release signée (facultatif)** : sans secrets, la release est signée avec la clé de *debug* (installable pour vos essais).
Pour une vraie clé : créez un keystore (`keytool -genkeypair -v -keystore tactime.jks -alias tactime -keyalg RSA -keysize 2048 -validity 10000`),
gardez-le précieusement (sans lui, impossible de mettre à jour l'appli), puis ajoutez dans *Settings → Secrets* :
`TACTIME_KEYSTORE_B64` (`base64 -w0 tactime.jks`), `TACTIME_KEYSTORE_PASSWORD`, `TACTIME_KEY_ALIAS`, `TACTIME_KEY_PASSWORD`.

## Alternative : Android Studio
Ouvrir ce dossier (Android Studio Ladybug ou plus récent, JDK 17). Il génère le wrapper Gradle (voir `gradle/wrapper-README.txt`).
`Build > Build APK(s)`.

## Installer sur le Galaxy A35 5G
1. Copiez l'APK sur le téléphone (câble, Drive, e-mail…).
2. Ouvrez-le ; autorisez « Installer des applis inconnues » pour l'application utilisée (Fichiers, Chrome…).
3. La version *debug* s'installe sous `fr.tactime.debug` (à côté d'une éventuelle release `fr.tactime`).
4. Au premier démarrage d'un minuteur / d'une séance, acceptez l'autorisation de **notifications**.

### Réglages Samsung recommandés (fiabilité des alarmes écran éteint)
- *Paramètres > Batterie > Limites d'utilisation en arrière-plan* : retirer TacTime des « applications en veille / en veille prolongée » ;
  *Paramètres > Applications > TacTime > Batterie* : choisir **Non restreint**.
- *Paramètres > Applications > Accès spécial > Alarmes et rappels* : autoriser TacTime (normalement automatique).
- Si l'alarme n'apparaît pas sur l'écran verrouillé : *Applications > TacTime > Notifications* → activer « Afficher en plein écran ».

## Nouveautés v1.3.1 — fiabilité
Séance d'intervalles reprise après mort du processus, alarme qui met la musique en pause, minuteur recalé en cas de changement d'heure, base Room prête pour les migrations. Détail : `docs/CHANGELOG.md`. **Ces changements n'ont pas encore été compilés : lancez la CI et lisez la section 5 de `docs/RAPPORT_VALIDATION.md`.**

## Nouveautés v1.3 — interface plus sobre et cohérente
- **Boutons unifiés selon le thème** : fini le rouge et le vert saturés sur les fonds photo. Trois familles de boutons dérivées de la couleur d'accent de chaque apparence : *principal* (START, Restart, Démarrer : couleur du thème), *verre sombre* (RESET, Laps, Pause : translucide, liseré fin) et *danger* (Stop, Arrêter : rouge sourd). Chaque fond photo a son propre accent, tiré automatiquement de ses teintes dominantes (turquoise, sable, bleu acier, cuivre…).
- Lisibilité sur photo : voile dégradé plus dense en haut et en bas, ombre légère sous les grands textes, panneau sombre derrière le tableau des tours. Contraste du texte blanc sur le bouton principal vérifié par calcul : ≥ 4,89:1 sur les 12 apparences.
- Cohérence : chips, barre de progression du minuteur, icône d'export, dates de l'historique, barre de navigation et cases de l'écran Apparence suivent aussi la couleur du thème. Boutons plus grands (zone tactile 64 dp ronds, 46 dp rectangulaires) et retour d'appui qui anime tout le bouton.
- Aperçu de conception : `docs/apercu-conception-v1.3.jpg` (maquette dessinée à partir de la palette, **pas une capture de l'appli**).

## Nouveautés v1.2
- **Temps visible sans ouvrir l'appli** : le chronomètre et le minuteur s'affichent en direct dans la barre de notifications et sur l'écran verrouillé (le défilement est assuré par le système, sans que l'appli tourne), avec boutons *Tour / Pause / Reset* et *Pause / +1 min / Arrêter*. Les séances d'intervalles affichent le compte à rebours de la phase. Réglage : *Paramètres > Chronomètre > Chrono et minuteur dans les notifications*.
- **Setup EMOM** (écran Intervalles, format EMOM) : durée de l'intervalle (30 s à 10 min : EMOM, E2MOM, E3MOM…), durée totale, travail continu ou travail + repos, exercices alternés à chaque intervalle.
- **Nouveau logo** (icône adaptative, icône thématique Android 13+) et **4 fonds d'écran** supplémentaires (apparences 9 à 12), recadrés et centrés sur leur sujet.

## Permissions et pourquoi
| Permission | Justification |
|---|---|
| `USE_EXACT_ALARM` / `SCHEDULE_EXACT_ALARM` (≤ Android 12L) | Déclencher l'alarme du minuteur à l'heure exacte (AlarmManager.setAlarmClock) |
| `FOREGROUND_SERVICE`, `FOREGROUND_SERVICE_MEDIA_PLAYBACK` | Sonnerie du minuteur et bips des intervalles écran éteint / autre appli au premier plan |
| `WAKE_LOCK` | Garder le CPU actif pendant une séance d'intervalles écran éteint |
| `POST_NOTIFICATIONS` | Notification obligatoire du service au premier plan (Android 13+) |
| `USE_FULL_SCREEN_INTENT` | Afficher l'écran de fin du minuteur sur l'écran verrouillé |
| `VIBRATE` | Vibrations (alarme, tours, intervalles) |
| `RECEIVE_BOOT_COMPLETED` | Reprogrammer l'alarme d'un minuteur en cours après un redémarrage |

Aucune permission Internet, stockage, localisation, contacts, micro ou caméra. L'export CSV passe par le sélecteur de fichiers Android.

## Structure
```
app/src/main/java/fr/tactime/
  domain/    logique pure et testée (chrono, tours, minuteur, saisie, intervalles, formats)
  core/      contrôleurs (StopwatchController, TimerController, IntervalController), haptique, notifications
  alarm/     AlarmManager, récepteurs, service de sonnerie
  interval/  service de séance (son/vibration, WakeLock)
  data/      Room (historique), DataStore (réglages), état persistant, export CSV
  ui/        thème (Lexend + couleurs des maquettes), composants, écrans, navigation
design-reference/  maquettes originales (référence visuelle)
docs/      interprétations, rapport de validation, check-list de tests sur appareil, licence de la police
```
