# Journal des changements

## 1.3.1
- **Intervalles** : la séance en cours est persistée (`RunStateStore.saveInterval`) et reprise après la mort du processus ou un redémarrage du téléphone (horloge monotone si possible, murale sinon) ; le service est relancé au retour au premier plan ; une séance terminée pendant que l'appli était morte est enregistrée dans l'historique. Calcul pur dans `IntervalRestore` (testé).
- **Intervalles** : `ToneGenerator` réutilisés (plus d'allocation par bip) ; les événements sonores sautés sont journalisés (`TacTimeIntervals`).
- **Alarme** : focus audio (la musique est mise en pause), `MediaPlayer.prepareAsync` (plus de blocage du thread principal).
- **Minuteur** : changement d'heure manuel (`TIME_SET`) → échéance murale recalculée et alarme reprogrammée (`TimerEngine.rebaseWallAfterTimeChange`, testé). `BootReceiver` n'est plus exporté.
- **Minuteur échu hors tension** : nouveau canal `timer_missed_v2` avec sonnerie d'alarme et vibration.
- **Données** : objet `Migrations` (vide) branché sur Room, dossier `app/schemas/` prévu ; règles dans le commentaire de `Migrations`.
- **Accessibilité** : descriptions TalkBack pour les icônes-boutons (Réglages, Retour, Exporter, Supprimer, Effacer).
- **Poids** : `bg_wallpaper_1` converti de PNG (2,7 Mo) en JPEG.
- **CI** : étape lint (rapport), rapports de tests/lint en artefact, Dependabot (Gradle + GitHub Actions).
- +6 tests unitaires (46 au total) — non exécutés dans cet environnement, voir `RAPPORT_VALIDATION.md`.

## 1.3.0
- Système de boutons unifié (`TacButton`, `BtnKind` PRIMARY / GLASS / DANGER) dérivé de l'accent du thème ; suppression des boutons rouge/vert saturés (START/RESET des fonds photo, Restart, Stop…).
- Accent propre à chacun des 10 fonds photo (calculé depuis leurs teintes dominantes) ; navigation, interrupteurs, chips, cases d'apparence, progression du minuteur, icône d'export et dates de l'historique suivent l'accent.
- Lisibilité : voile dégradé sur les photos, ombre des grands textes, panneau sombre derrière le tableau des tours (fonds photo).
- Boutons plus grands ; l'animation d'appui s'applique au bouton entier.
- Version 1.3.0 (code 4).

## 1.2.0
- Notifications en direct : chrono et minuteur visibles hors de l'appli (barre de notifications, écran verrouillé) avec boutons d'action ; compte à rebours de phase pour les intervalles ; réglage dédié.
- Setup EMOM : intervalle réglable, durée totale, travail continu, exercices alternés ; durée = tours × intervalle ; le nombre d'intervalles ne quitte plus l'EMOM ; titre et paramètres d'historique EMOM.
- 4 nouveaux fonds d'écran (apparences 9-12), recadrés et centrés sur leur sujet ; grille d'apparence sur deux rangées.
- Nouveau logo : icône adaptative + icône monochrome.
- Domaine : `IntervalConfig` étendu (+7 tests, 40 au total) ; données : réglages `liveNotification`, `iv_emom_interval`, `iv_exercises`.

## 1.1.0
- Base : dépôt GitHub fourni (correctif `@OptIn(ExperimentalTextApi::class)` conservé).
- Chrono : flash de fond à chaque tour (réglage « Flash à chaque tour »), couleur verte/rouge de la ligne du tour en cours, pastilles MEILLEUR / PLUS LENT / écart, ligne du tour en cours surlignée.
- Historique : pastille de type, histogramme des tours et amplitude dans le détail.
- Intervalles : aperçu « Suivant : … » pendant la séance.
- Domaine : `LapMath.spreadMs`, `LapMath.isAheadOfPrevious`, `IntervalPlanner.next` (+3 tests, 33 au total).
- Gradle : contrôles lint non bloquants pour l'APK release (`lint { checkReleaseBuilds = false; abortOnError = false }`) ; version 1.1.0 (code 2).
- AppRoot : variable locale à la place de `nav.detailId!!`.

## 1.0.0
- Première version : chrono, minuteur, intervalles, historique, paramètres, 8 thèmes.
