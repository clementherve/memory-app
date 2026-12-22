# Journal des modifications

Les versions suivent les tags `vX.Y.Z` ; chaque tag publie l'APK signé dans les Releases GitHub,
avec la section correspondante de ce fichier comme notes.

## [0.0.7] - 2026-12-22

### Ajouté
- **Nombre de nouvelles cartes automatique** (Réglages) : calculé chaque jour d'après les bonnes
  réponses des 14 derniers jours, les révisions prévues dans la semaine et la durée des séances.

### Modifié
- La journée commence à 4 h du matin et non à minuit : une séance qui se prolonge tard compte pour
  un seul jour dans les révisions, les scores et la série.

## [0.0.6] - 2026-12-22

### Ajouté
- **Repères** : chacune des 65 dates de l'histoire de France a un moyen mnémotechnique, affiché à la
  découverte de la carte et après chaque réponse. Champ `hook` du format des paquets.
- **Découverte des nouvelles cartes** : une nouvelle carte est montrée avec sa réponse, puis
  demandée quelques cartes plus tard, au lieu d'être devinée d'emblée.
- **Scores** : pourcentage de bonnes réponses pour chaque élément, et note de A (très facile) à E
  (très difficile) pour chaque paquet à partir de 10 réponses.
- **Chronologie** des paquets datés (histoire de France, présidents français et américains). Champ
  `timeline` du format des paquets.

## [0.0.5] - 2026-12-06

### Ajouté
- **Mises à jour dans l'appli** : au lancement, l'appli cherche une nouvelle version dans les
  Releases GitHub et propose de l'installer (accueil, ou Réglages → Mises à jour). Il faut une
  fois autoriser l'appli à installer des applications.

### Modifié
- **Rappel actif** : masque seulement les choix du QCM, pour retrouver la réponse de tête avant de
  les afficher ; les réponses à saisir et la correction ne changent pas.
- Rappel des mots : « Ajouter » devient le bouton principal, « J'ai fini » demande confirmation.

## [0.0.4] - 2026-12-06

### Ajouté
- **Rappel actif** (Réglages) : la réponse reste masquée, on la cherche de tête, on l'affiche puis
  on s'auto-évalue (Oublié, Difficile, Je savais).
- **Entraînement libre** : quand rien n'est dû ni nouveau (deuxième séance du jour), la séance
  reprend les cartes déjà vues, d'abord celles ratées ou difficiles aujourd'hui, puis les moins
  sûres. Une carte déjà révisée dans la journée garde sa programmation.

## [0.0.3] - 2026-12-05

### Ajouté
- Paquets : présidents des États-Unis (rang → président, président → année), 50 États américains
  (capitale, code postal), drapeaux des 193 pays de l'ONU.
- Format des paquets : `largePrompt` / `largeAnswer` pour afficher en grand, `distractorsFrom`
  pour tirer les mauvaises réponses du QCM dans le même groupe.

## [0.0.2] - 2026-12-05

### Ajouté
- Interface en anglais, français et espagnol, avec choix de la langue.
- Import de paquets depuis un dépôt GitHub public (dépôt, dossier ou fichier).
- Option pour masquer la carte de conseils de l'accueil.

## [0.0.1] - 2026-12-05

Première version : séance du jour (mots à retenir, échauffement, révisions FSRS, rappel différé),
paquets JSON, statistiques, rappel quotidien, export/import des données.
