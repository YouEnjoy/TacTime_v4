Le fichier gradle-wrapper.jar (binaire) n'a pas pu être généré dans l'environnement de création (pas d'accès réseau
aux serveurs Gradle). Deux options :
  1) Android Studio : ouvrir le dossier, il génère/télécharge tout seul.
  2) Ligne de commande : installer Gradle 8.10.2 puis lancer `gradle wrapper --gradle-version 8.10.2`.
Le workflow GitHub Actions (.github/workflows/build.yml) n'a pas besoin du wrapper.
