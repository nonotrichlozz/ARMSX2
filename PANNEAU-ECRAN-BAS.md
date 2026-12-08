# ARMSX2 GT3 : panneau de l'écran du bas

Ce fork d'ARMSX2 modifie le panneau qui s'affiche sur le second écran (Retroid Pocket Duo, Ayn Thor…). Il n'est pas maintenu par l'équipe d'ARMSX2.

## Ce qui change

- **Cases placées librement.** Chaque case reste dans la grille (6 × 6) à l'endroit où vous la posez, sans trou ni décalage.
- **Éditeur sur l'écran du bas.** On peut y déplacer, agrandir, retirer ou ajouter des cases au doigt.
- **Disposition par jeu**, avec l'option « Même disposition pour tous les jeux ».
- **Jaquette** aux proportions de l'image, sans cadre ni texte. Le titre est dans la case « Jeu ».
- **Case « Résolution »** : passe de x2 à x3, et inversement, en direct.
- **Outil mémoire** (case absente par défaut) : cherche en lecture seule où le jeu range une valeur.
- **La manette reste au jeu** quand vous touchez l'écran du bas : plus besoin de retoucher l'écran du haut. Seule exception : pendant que vous tapez le nom d'une adresse dans l'Outil mémoire. La manette revient au jeu dès que la fiche du nom se ferme.
- La carte GT3 des versions précédentes a été retirée.

## Installer

1. Ouvrez le dernier build réussi de *Android APK (GT3 map)* dans l'onglet **Actions** du dépôt.
2. Téléchargez l'artefact `armsx2-gt3map-apk`.
3. Installez `app-github-release.apk`.

Les builds sont signés avec la même clé (secret `GT3_DEBUG_KEYSTORE_B64`). Une nouvelle version s'installe donc par-dessus l'ancienne sans rien perdre.

## Activer le panneau

☰ → **Paramètres** → **Appli** → activer **Panneau écran secondaire**.

## Modifier la disposition (écran du bas)

1. Ouvrez le mode édition :
   - touchez le crayon **✎** en haut à droite de l'écran du bas ;
   - ou appuyez longuement sur le fond du panneau, ou sur une case d'information (FPS, Jeu, Jaquette…) ;
   - ou, depuis l'écran du haut, ☰ → Paramètres → Appli → **Modifier la disposition sur l'écran du bas**.
2. Modifiez les cases :
   - **glisser** une case la déplace ;
   - **glisser son coin ◢** (en bas à droite) l'agrandit ou la réduit ;
   - toucher **✕** (en haut à gauche) la retire.

   Les cases s'aimantent à la grille. Un déplacement qui recouvrirait une autre case est refusé : la case revient à sa place et clignote en rouge.
3. Les boutons du haut :
   - **+ Ajouter** ajoute une case depuis la liste ;
   - **Réinitialiser** remet la disposition par défaut (touchez deux fois : « Confirmer ? ») ;
   - **Terminé** quitte le mode édition. Chaque modification est enregistrée dès qu'elle est faite.

Le réglage *Même disposition pour tous les jeux* est en haut de l'éditeur et dans Paramètres → Appli.
- Désactivé :
  - pendant une partie, vous modifiez la disposition de ce jeu ;
  - depuis la bibliothèque, vous modifiez celle des jeux qui n'en ont pas de propre.
- Activé : une seule disposition pour tous. Si vous l'activez pendant une partie, la disposition de ce jeu devient celle de tous.

Dans Paramètres → Appli → **Disposition du panneau**, cocher ou décocher une case l'ajoute ou la retire tout de suite sur l'écran du bas. Une case cochée prend la première place libre.

**Disposition par défaut :**
- en haut : Pause / Reprendre (grande), Sauvegarder, Charger ;
- dessous : FPS, FRAME, Photo, Résolution ;
- à droite : la jaquette, avec le titre du jeu en dessous.

## Case Résolution

Chaque appui passe de x2 à x3, et inversement. La case affiche la valeur actuelle. Elle ignore un second appui dans les 1,5 seconde. Si le changement échoue, elle remet l'ancienne valeur et affiche « Échec ».

- Par défaut, la valeur ne vaut que jusqu'à l'arrêt du jeu.
- Pour la garder : Paramètres → Appli → **Case Résolution : mémoriser pour ce jeu**. Elle est alors enregistrée comme réglage propre au jeu.

## Macros

Les cases Macro 1 à 4 ne sont pas affichées par défaut. Une macro sans boutons apparaît grisée et ne fait rien.

1. ☰ → **Paramètres** → **Commandes** → section **Macros** : touchez pour l'ouvrir.
2. Touchez la ligne **Macro 1**. Elle indique « Non défini » tant qu'elle est vide.
3. Touchez les boutons que la macro doit presser ensemble, puis **Enregistrer**.

Ensuite, ajoutez la case **Macro 1**, avec la puce dans Paramètres → Appli → Disposition du panneau ou avec **+ Ajouter** dans l'éditeur.

## Outil mémoire (lecture seule)

Il sert à trouver où le jeu range une valeur, par exemple la position de la voiture dans Gran Turismo 3. Il ne fait que lire la mémoire du jeu : il ne peut rien y écrire.

**L'ouvrir.** Ajoutez la case **Outil mémoire**, absente par défaut : puce dans Paramètres → Appli → Disposition du panneau, ou **+ Ajouter** dans l'éditeur. Pendant une partie, touchez la case. **Fermer** revient au panneau sans perdre le scan. Le scan et les adresses suivies restent aussi quand l'appli passe en arrière-plan (partage, bouton Accueil, veille) : l'outil est alors fermé, touchez de nouveau la case pour le retrouver.

**Les boutons du bas :**
- **Nouveau scan** : toutes les adresses de la RAM du jeu (32 Mo) qui contiennent un nombre à virgule (float 32 bits) deviennent candidates.
- **A changé**, **N'a pas changé**, **A augmenté**, **A diminué** : gardent les candidats dont la valeur a changé, n'a pas changé, a monté ou a baissé depuis le scan précédent.
  Pour « A changé » et « N'a pas changé », un écart de moins de 0,1 % ne compte pas (moins de 0,001 pour un nombre plus petit que 1). En effet, une voiture arrêtée tremble un peu sur ses suspensions.
- **Égal à…** : un pavé numérique ; garde les valeurs égales au nombre tapé, arrondi (12.5 garde de 12.45 à 12.55).

Le scan tourne en arrière-plan et le jeu ne l'attend pas. La durée du scan s'affiche à côté du nombre de candidats.

**À gauche**, les candidats et leur valeur en direct : les 50 premiers, ou tous s'il en reste 50 ou moins. Touchez un candidat pour le suivre (★), touchez-le encore pour ne plus le suivre.

**À droite**, les adresses suivies. Touchez-en une pour la nommer (nom tapé, ou voiture_x, voiture_y, voiture_z, vitesse) ou la **Retirer**.
- **Enregistrer** écrit `Android/data/com.armsx2.gt3map/files/memoire/<série>.json`, par exemple `SCES-50294.json` : le jeu, sa série, son CRC, puis pour chaque adresse son nom, son adresse et sa valeur à ce moment. Le fichier est relu à la prochaine ouverture de l'outil pour ce jeu.
- **Exporter** enregistre, puis ouvre le menu Partager d'Android sur l'écran du haut, avec le contenu du fichier. Le jeu se met en pause pendant ce temps : au retour, touchez **Reprendre** sur l'écran du haut.

Les adresses sont celles de la RAM EE (de 0x00000000 à 0x01FFFFFC), comme dans le débogueur de PCSX2.

**Trouver la position de la voiture (méthode courte).** Ne mettez pas le jeu en pause pendant les scans.

**Gardez le frein appuyé pendant chaque scan fait à l'arrêt** (Carré dans Gran Turismo 3). Avec une boîte automatique, une voiture arrêtée avance toute seule au ralenti, et sa position change.
1. Voiture arrêtée sur la piste : **Nouveau scan**.
2. Attendez 2 secondes sans bouger : **N'a pas changé**. Recommencez deux ou trois fois.
3. Roulez un peu, arrêtez-vous et attendez 2 secondes que la voiture soit immobile : **A changé**. Attendez encore : **N'a pas changé**.
4. Répétez l'étape 3 (tout droit, en tournant, en marche arrière) jusqu'à moins de 50 candidats.
5. Regardez la liste en roulant : les coordonnées bougent avec la voiture, souvent trois adresses qui se suivent (x, y, z, à 4 octets d'écart). Suivez-les, nommez-les, **Enregistrer**, **Exporter**.

## Pour les développeurs

- Code ajouté : `platforms/android/app/src/main/java/com/armsx2/SecondScreenGrid.kt`. Il contient le modèle de disposition (`SecondScreenLayout`) et la vue grille avec l'éditeur (`PanelGrid`).
- Outil mémoire : `platforms/android/app/src/main/cpp/memscan.cpp` (le scan, en lecture seule) et `platforms/android/app/src/main/java/com/armsx2/MemoryTool.kt` (l'écran et le fichier JSON).
- Lancement depuis ES-DE : `platforms/android/app/src/main/java/com/armsx2/FrontendUri.kt` (test : `src/test/.../FrontendUriTest.kt`). ES-DE envoie le jeu sans autorisation de lecture et avec son propre nom de dossier (`ps2`). Le lien est donc refait à travers le dossier de jeux que l'appli a reçu (`PS2`, majuscules ignorées) : c'est le même lien que celui de la bibliothèque. Il est appelé dans `runtime/MainActivityRuntime.kt`, `handleExternalLaunchIntent` (2 lignes).
- Modifiés :
  - `SecondScreen.kt` : construction du panneau, jaquette, case Résolution ; fenêtre du panneau non focusable (`FLAG_NOT_FOCUSABLE`), sauf pendant la saisie d'un nom dans l'Outil mémoire ;
  - `SecondScreenTiles.kt` : case `RESOLUTION` ; l'ancienne liste ordonnée est retirée ;
  - `ui/settings/AppTab.kt` : réglages.
- Préférences : `secondScreen.grid` (disposition commune), `secondScreen.grid.game.<série>` (disposition par jeu), `secondScreen.grid.shared`, `secondScreen.resolution.remember`.
- Build : `.github/workflows/android-gt3.yml`, déclenché par un push sur `feature/gt3-map`.

## Licence

ARMSX2 est distribué sous GPL-3.0, et ce fork aussi. Les mentions de licence d'origine sont conservées. Aucun jeu ni BIOS n'est fourni.
