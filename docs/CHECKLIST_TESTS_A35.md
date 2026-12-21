# Check-list de tests à exécuter sur le Galaxy A35 5G

Je n'ai pu exécuter aucun de ces tests (pas d'appareil, pas de compilation). Cochez au fur et à mesure ; envoyez-moi les échecs.

## Précision (critique)
- [ ] Chrono : START, verrouiller l'écran 10 min, déverrouiller → comparer à un chronomètre de référence (écart attendu < 0,1 s).
- [ ] Chrono en marche → passer 5 min dans une autre appli → revenir : temps exact, pas de remise à zéro.
- [ ] Chrono en marche → balayer TacTime des applis récentes → rouvrir : temps exact (mort du processus, sans redémarrage).
- [ ] Chrono en marche → redémarrer le téléphone → rouvrir : avertissement « temps estimé » affiché, valeur plausible.
- [ ] Naviguer Chrono ↔ Minuteur ↔ Intervalles ↔ Historiques avec un chrono et un minuteur en cours : aucune réinitialisation.
- [ ] 10 tours : chaque tour + cumul cohérents ; tours croissants ET décroissants colorés correctement (vs préc.).

## Alarmes en arrière-plan (critique)
- [ ] Minuteur 1 min, écran verrouillé : sonnerie + vibration à l'heure, écran de fin sur l'écran verrouillé.
- [ ] Idem avec une autre appli au premier plan ; avec « Ne pas déranger » (l'alarme doit sonner) ; volume d'alarme à 0 (vibration seule).
- [ ] Minuteur 3 min → pause → reprise → +1m : l'échéance suit.
- [ ] Minuteur 2 min → redémarrer le téléphone avant l'échéance → l'alarme est reprogrammée (ou notification si échu pendant l'arrêt).
- [ ] Bouton « Arrêter l'alarme » et action « Arrêter » de la notification.
- [ ] Intervalles Tabata (5 s de préparation), écran verrouillé : bips/vibrations à chaque phase, 3 tics avant chaque changement, fin de séance.
- [ ] Intervalles 5 min avec lecture de musique : les bips restent audibles. Appel entrant en cours de séance : comportement à noter.
- [ ] Après ≥ 5 min écran éteint : aucune dérive perceptible des phases.

## Persistance
- [ ] Séances Chrono / Minuteur / Intervalles présentes dans Historique, après fermeture de l'appli et après redémarrage.
- [ ] Filtres, détail (tours, paramètres, résultat), suppression individuelle + confirmation, suppression par catégorie + confirmation.
- [ ] Export CSV : fichier créé via le sélecteur, ouvrable dans Excel / Sheets, accents corrects.
- [ ] Réglages (thème, chaque interrupteur) conservés après redémarrage ; préréglages de minuteur conservés.

## Réglages (chacun doit avoir un effet visible)
- [ ] Centièmes, millisecondes, tour précédent, meilleur, plus lent, écart, statistiques, comparaison, vibrations (2), son de clic, touches de volume, écran allumé, alarme (vibration / volume progressif).

## Visuel (comparer aux maquettes de `design-reference/`)
- [ ] 4 écrans + paramètres + historique sur les thèmes 1, 2 et au moins un fond photo : proportions, couleurs, icônes, alignements.
- [ ] Aucun texte coupé, rien sous la barre d'état ni sous la barre de gestes ; taille de police système « grande ».

## Nouveautés v1.1 (à vérifier visuellement)
- [ ] Chrono : à chaque tour, le fond s'éclaircit brièvement ; désactivable (Paramètres > Chronomètre > « Flash à chaque tour »).
- [ ] Chrono avec « Comparer chaque tour au précédent » : « Tour NN » vert puis rouge quand le tour dépasse le précédent ; blanc au 1er tour.
- [ ] Tableau : pastilles MEILLEUR / PLUS LENT / écart lisibles, ligne du tour en cours surlignée, rien de coupé.
- [ ] Historique : pastille de couleur par type ; détail d'une séance avec ≥ 2 tours : histogramme (barres verte/rouge) et ligne Meilleur / Plus lent / Amplitude.
- [ ] Intervalles en cours : ligne « Suivant : … » correcte à chaque phase, « Dernière phase » à la fin.

## Nouveautés v1.2 (à vérifier sur le téléphone)
- [ ] Au 1er START du chrono, Android demande l'autorisation de notifications ; l'accepter.
- [ ] Chrono lancé puis appli quittée (accueil) : une notification « Chronomètre » avec le temps qui défile apparaît dans le volet et sur l'écran verrouillé ; vérifier l'avance (comparer à l'écran de l'appli).
- [ ] Boutons de la notification : *Tour* ajoute un tour (visible dans l'appli), *Pause* fige l'affichage, *Reprendre* repart sans perte, *Reset* efface la notification et enregistre l'historique.
- [ ] Balayer l'appli des récents avec un chrono en cours : la notification reste ; la rouvrir restitue le temps exact.
- [ ] Minuteur en cours : compte à rebours dans la notification ; *Pause*, *+1 min*, *Arrêter* ; à zéro la sonnerie démarre et la notification « en cours » disparaît.
- [ ] Séance d'intervalles écran éteint : la notification montre la phase et son compte à rebours, change à chaque phase, se fige en pause.
- [ ] Paramètres > Chronomètre > « Chrono et minuteur dans les notifications » désactivé : aucune notification en direct.
- [ ] Intervalles > format EMOM : carte « Setup EMOM » ; intervalle 2 min + durée 20 min = 10 intervalles ; « Total » cohérent ; travail continu sans repos.
- [ ] EMOM avec 3 exercices : le nom s'affiche et alterne à chaque intervalle ; « Suivant » annonce le bon exercice ; la séance s'arrête pile à la durée totale.
- [ ] Historique d'une séance EMOM : titre (« EMOM 12 min »), intervalle et exercices dans les paramètres.
- [ ] Apparences 9 à 12 : le sujet est bien centré sur Chrono et reste lisible sur les autres écrans ; grille sur 2 rangées sans débordement.
- [ ] Icône : logo net et centré sur l'écran d'accueil (rond/carré), et en icône thématique si activée (Android 13+).

## Interface v1.3 (à vérifier visuellement sur le téléphone)
- [ ] Chrono sur les 12 apparences : START (couleur du thème) et RESET (verre sombre) harmonieux avec le fond, aucun rouge/vert vif ; texte des boutons net.
- [ ] En marche : *Laps* (verre) et *Stop* (rouge sourd) ; en pause : *Reset* (verre) et *Restart* (couleur du thème). Zones tactiles confortables (pouce).
- [ ] Minuteur, Intervalles : « Démarrer » / « Terminer » / « Arrêter l'alarme » cohérents avec le thème ; barre de progression du minuteur à la couleur du thème.
- [ ] Fonds photo : titre et temps lisibles (ombre + voile dégradé) ; tableau des tours dans un panneau sombre lisible ; barre de navigation sombre teintée.
- [ ] Paramètres > Apparence : chaque case montre l'aperçu de son thème ; interrupteurs à la couleur du thème choisi.
- [ ] Historique : puces de filtre, icône d'export et dates à la couleur du thème.
- [ ] Appui sur un bouton : tout le bouton (fond compris) réagit légèrement, sans scintillement.
