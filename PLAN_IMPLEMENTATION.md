# Plan d’implémentation de MySudoku

**Statut** — Validé et implémenté.

MySudoku sera une application Android personnelle de sudoku classique, entièrement en Kotlin et Jetpack Compose, jouable hors ligne et sans publicité. Elle part du module `app` existant, qui utilise déjà Material 3 et prend en charge Android 11 (API 30) et les versions suivantes. [Configuration du module](app/build.gradle.kts)

## Parcours de jeu

| Écran | Comportement prévu |
| --- | --- |
| Accueil | « Nouvelle grille » ouvre le choix du niveau. « Reprendre » permet de revenir à la partie sauvegardée. « Progression » ouvre les statistiques et les succès. |
| Choix du niveau | Un panneau s’ouvre en bas de l’écran pour choisir Facile, Moyen ou Difficile. L’application génère la grille et affiche un indicateur pendant l’attente. Si une partie est en cours, le joueur confirme son remplacement. Elle reste disponible jusqu’à la sauvegarde de la nouvelle grille. |
| Partie | La grille est au centre, avec le niveau et le chrono au-dessus et un pavé de 1 à 9 en dessous. Après avoir touché une case modifiable, le joueur peut saisir un chiffre, l’effacer ou annuler ses derniers coups. Les saisies sont sauvegardées pour permettre de reprendre la partie après fermeture de l’application. |
| Victoire | La vérification est automatique après la dernière saisie correcte. Une coche animée apparaît dans une fenêtre qui affiche le niveau, la durée et les succès éventuellement débloqués. « Nouvelle grille » rouvre le choix du niveau et « Accueil » ramène au menu. |
| Progression | Le joueur retrouve ses statistiques générales, ses résultats par difficulté et les conditions de déblocage des succès. |

**Saisie.** Les chiffres de départ sont fixes. Chaque chiffre incorrect est signalé dès sa saisie en le comparant à la solution de la grille, y compris si le chiffre est unique dans sa ligne, sa colonne et son bloc. Il reste visible et modifiable. Le joueur peut corriger autant de fois qu’il le souhaite. Effacer et Annuler sont les deux aides de la première version. Annuler restaure la valeur précédente, y compris après un effacement.

**Chrono.** Il mesure le temps passé sur la grille active avec l’application au premier plan. Il se met en pause en quittant l’écran ou en passant en arrière-plan, reprend avec la partie et s’arrête à la résolution.

## Génération et difficulté

1. Construire une grille complète aléatoire par recherche avec retour arrière en mélangeant l’ordre des chiffres candidats.
2. Retirer des chiffres dans un ordre aléatoire. Après chaque retrait, compter les solutions avec un solveur qui s’arrête à la deuxième. Garder le retrait si la grille a toujours une solution unique.
3. Évaluer la grille au fil des retraits, à partir de 35 cases vides, au moyen d’un solveur logique qui essaie d’abord les techniques les plus simples. Garder une grille qui correspond au niveau demandé. Ajuster ce seuil après avoir essayé les grilles des trois niveaux.

| Niveau | Techniques nécessaires à la résolution |
| --- | --- |
| Facile | Une case peut être remplie dès qu’il ne lui reste qu’un chiffre possible. Cette technique suffit pour la grille entière. |
| Moyen | Il faut aussi repérer un chiffre qui n’a qu’une seule place possible dans une ligne, une colonne ou un bloc. |
| Difficile | Il faut au moins une déduction supplémentaire, par exemple éliminer un candidat grâce à son alignement dans un bloc ou repérer une paire de candidats dans une unité. |

La génération tourne dans une coroutine hors du thread d’interface, avec une limite de calcul et une annulation possible. Si la limite est atteinte, l’application tire une grille du niveau dans une petite réserve locale produite par le moteur, la remélange par des permutations valides puis la vérifie. L’objectif est de rester sous deux secondes sur le téléphone de test. Chaque grille livrée doit être résoluble par les techniques annoncées.

## Statistiques et succès

- Afficher le nombre total de grilles résolues, puis le nombre, le meilleur temps et le temps moyen pour chaque difficulté. Les temps apparaissent dès la première victoire au niveau concerné.
- Proposer trois premiers succès avec leur condition et leur progression. « Première grille » se débloque après une victoire, « Dix grilles » après dix victoires et « Tous les niveaux » après une victoire à chaque difficulté.
- Comptabiliser une victoire une seule fois par partie. Les compteurs, records et succès restent disponibles après un redémarrage.

## Design et accessibilité

- Créer un thème Material 3 sobre avec un fond blanc cassé, du texte anthracite et un accent vert pin. Le thème sombre suit le réglage Android. L’interface de départ est en français.
- Donner la priorité à la grille carrée, avec des séparations plus marquées entre les blocs de 3 × 3. Distinguer les chiffres de départ par leur graisse, la sélection par un contour et les erreurs par la couleur et un soulignement. Mettre légèrement en évidence la ligne, la colonne et le bloc de la case sélectionnée.
- Adapter la taille de la grille à la largeur et à la hauteur disponibles. Disposer le pavé sur deux rangées sur les petits écrans et garder des cibles de 48 dp pour le pavé et les commandes. Donner à chaque case une description TalkBack indiquant sa position, sa valeur et son état. [Accessibilité dans Compose](https://developer.android.com/codelabs/jetpack-compose-accessibility)
- Limiter l’animation de victoire à une coche et à l’apparition du résultat. Respecter le réglage système des animations et garder les boutons utilisables dès l’affichage du résultat.

## Architecture et sauvegarde

| Partie du module `app` | Responsabilité |
| --- | --- |
| `domain` | Modèles immuables de grille et de partie. Règles, vérification de solution, génération et évaluation de la difficulté en Kotlin pur. |
| `data` | Dépôt qui enregistre la partie courante et les données de progression dans un DataStore typé en JSON. Le format versionné contient l’identifiant de la partie, le niveau, les chiffres de départ, la solution, les saisies, un historique borné pour l’annulation, la durée cumulée et l’état de victoire. |
| `ui` | Écrans Compose et navigation entre l’accueil, la partie et la progression. Un `ViewModel` expose l’état par `StateFlow` et traite les actions du joueur. Les écrans collectent cet état en suivant le cycle de vie Android. |

Enregistrer les coups au fil de la partie et la durée périodiquement ainsi qu’à la mise en pause. Quand la grille est résolue, une seule transaction marque la partie terminée et met à jour ses statistiques et ses succès avant l’affichage de la victoire. La transaction vérifie l’identifiant et l’état de la partie courante. Si l’application est fermée sur le résultat, celui-ci reste disponible à la réouverture. [Persistance et transactions avec DataStore](https://developer.android.com/topic/libraries/architecture/datastore)

## Étapes et vérifications

1. **Moteur Kotlin.** Implémenter les règles, le solveur et le générateur. Vérifier sur des graines reproductibles la validité des grilles, l’unicité des solutions, la variété des grilles et le classement par niveau. Vérifier aussi la génération de secours.
2. **Partie et sauvegarde.** Relier la saisie, la correction, l’annulation et le chrono au dépôt local. Tester la protection des cases fixes, le signalement immédiat d’un chiffre incorrect, l’annulation d’un effacement et la reprise après fermeture. Après la restauration d’une victoire, vérifier que les compteurs correspondent à une seule victoire.
3. **Écrans Compose.** Construire l’accueil, le choix du niveau, la grille, la victoire animée et la progression. Faire un test de bout en bout avec une grille connue, du choix du niveau au lancement de la grille suivante. Vérifier les thèmes clair et sombre, le rendu sur un petit écran, TalkBack et les animations désactivées.
4. **Validation Android.** Exécuter `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug` et les tests Compose avec `./gradlew :app:connectedDebugAndroidTest`. Essayer le parcours complet en mode avion sur un émulateur ou un téléphone Android, puis vérifier le temps de génération pour les trois niveaux.
