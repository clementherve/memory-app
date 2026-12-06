# Mémoire

Application Android d'entraînement de la mémoire, fondée sur ce que la recherche sait faire
fonctionner : la **répétition espacée** et le **rappel actif**, plus quelques exercices de mémoire
de travail et de mémoire épisodique.

## La séance du jour (5, 10 ou 20 minutes)

1. **Mots à retenir** : 8 à 15 mots affichés un par un.
2. **Échauffement** (10 min et plus) : empan de chiffres (à l'endroit, à l'envers) ou blocs de
   Corsi, à difficulté adaptative.
3. **Révisions** : les cartes dues, les plus menacées d'oubli d'abord (algorithme FSRS-5), puis de
   nouvelles cartes si le temps le permet. QCM tant que la carte est jeune, saisie ensuite.
   Une carte ratée revient quelques questions plus tard.
   S'il n'y a plus rien de dû ni de nouveau (deuxième séance du jour), la séance devient un
   **entraînement libre** sur les cartes déjà vues : d'abord celles ratées ou difficiles aujourd'hui,
   puis les moins sûres. Une carte déjà révisée dans la journée garde sa programmation.
   Avec l'option **Rappel actif** (Réglages), les choix du QCM restent masqués : on cherche d'abord
   la réponse de tête, puis on affiche les choix.
4. **Rappel différé** des mots du début.

La durée varie selon le nombre de cartes à réviser : elle ne dépasse pas le budget choisi.

## Contenus

Paquets intégrés (`app/src/main/assets/packs/`) : départements, dates de l'histoire de France,
présidents de la Ve République, présidents des États-Unis, États américains (capitale, code),
drapeaux des 193 pays de l'ONU, tables de multiplication, 100 mots d'espagnol.
On en ajoute un en écrivant un fichier JSON : voir [docs/PACKS.md](docs/PACKS.md). Un paquet peut
être :

- intégré à l'appli (déposé dans `assets/packs/`) ;
- importé depuis un fichier du téléphone (onglet Paquets → Importer un fichier) ;
- importé depuis un dépôt GitHub public (onglet Paquets → Depuis GitHub) : adresse `propriétaire/dépôt`,
  lien vers un dossier ou un fichier. Réimporter un paquet du même `id` le met à jour sans perdre la
  progression.

## Langues

Interface en anglais (par défaut), français et espagnol (`res/values*/strings.xml`), choisie selon la
langue du téléphone, ou dans Réglages → Langue (Android 13 et plus). Les listes de mots du rappel
différé existent dans les trois langues (`assets/words_*.txt`). Le contenu des paquets, lui, reste
dans la langue où il a été écrit.

## Données

Tout est stocké localement (SQLite). Réglages → Exporter produit un fichier JSON complet
(progression, historique, réglages, paquets personnels) que Réglages → Importer restaure.

## Mises à jour

À chaque lancement, l'appli interroge les Releases du dépôt public `clementherve/memory-app`
(API GitHub, sans compte) ; si une version plus récente existe, l'accueil propose de l'installer,
ainsi que Réglages → Mises à jour. L'APK est téléchargé puis confié à l'installateur Android, qui
demande une confirmation (et, la première fois, l'autorisation d'installer des applications).
Android n'accepte la mise à jour que si l'APK est signé avec la même clé : une version de
développement (signée avec la clé de debug) ne vérifie pas automatiquement.

## Construire

```sh
./gradlew assembleDebug          # app/build/outputs/apk/debug/app-debug.apk
./gradlew testDebugUnitTest      # tests (FSRS, planificateur, validation des paquets)
./gradlew installDebug           # installe sur le téléphone branché
```

`./gradlew assembleRelease` donne un APK optimisé (`app/build/outputs/apk/release/`).

### Signature

Android n'accepte de mettre à jour l'appli qu'avec un APK signé par la **même clé**. Pour pouvoir
installer indifféremment les APK construits en local ou par la CI, créez une fois une clé :

```sh
keytool -genkeypair -v -keystore memoire-release.jks -alias memoire -keyalg RSA -keysize 4096 -validity 10000
```

puis un `keystore.properties` à la racine (ignoré par git) :

```properties
storeFile=/chemin/absolu/vers/memoire-release.jks
storePassword=…
keyAlias=memoire
keyPassword=…
```

Pour la CI GitHub (`.github/workflows/build.yml`), ajoutez les secrets `ANDROID_KEYSTORE_BASE64`
(`base64 -i memoire-release.jks`), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` et
`ANDROID_KEY_PASSWORD`. Sans clé, l'APK est signé avec la clé de debug.

### Publier une version

```sh
git tag v0.0.2 && git push origin v0.0.2
```

Le workflow `release.yml` construit l'APK signé et le publie dans les Releases GitHub
(il refuse de publier sans les secrets de signature).

Passer d'un APK signé avec la clé de debug à un APK signé avec votre clé impose de désinstaller
l'appli : **exportez d'abord vos données** (Réglages → Exporter), puis réimportez-les.

## Organisation du code

| Dossier | Rôle |
|---|---|
| `srs/` | Algorithme FSRS-5 |
| `content/` | Format des paquets, génération des cartes, vérification des réponses |
| `data/` | Base SQLite, réglages, sauvegarde |
| `update/` | Mises à jour depuis les Releases GitHub |
| `session/` | Planification de la séance, procédure adaptative des empans |
| `stats/` | Calcul des statistiques |
| `ui/` | Écrans Compose |
| `reminder/` | Rappel quotidien (WorkManager) |

### Ajouter un exercice de mémoire de travail

1. Une valeur dans l'enum `Warmup` (`session/SessionPlanner.kt`).
2. Un composable dans `ui/exercises/` qui appelle `onDone(score, essais)`.
3. Une branche dans `SessionScreen` et une série dans `StatsScreen`.
