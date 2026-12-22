# Format des paquets

Un paquet est un tableau : des **éléments** (les lignes) et des **modèles** de cartes qui
transforment chaque élément en questions. `{champ}` est remplacé par la valeur du champ.

```json
{
  "id": "capitales-europe",
  "title": "Capitales d'Europe",
  "description": "Les 27 pays de l'UE.",
  "category": "Géographie",
  "ignorePrefixes": ["le ", "la ", "l'"],
  "templates": [
    { "id": "capitale", "label": "Pays → capitale",
      "prompt": "Quelle est la capitale de {pays} ?", "answer": "{capitale}" },
    { "id": "pays", "label": "Capitale → pays",
      "prompt": "{capitale} est la capitale de…", "answer": "{pays}", "mode": "choice" }
  ],
  "items": [
    { "id": "it", "pays": "l'Italie", "capitale": "Rome" },
    { "id": "pt", "pays": "le Portugal", "capitale": "Lisbonne" }
  ]
}
```

## Paquet

| Champ | Obligatoire | Rôle |
|---|---|---|
| `id` | oui | minuscules, chiffres, `-` et `_`. Ne le changez plus ensuite : la progression y est liée. |
| `title` | oui | nom affiché |
| `description`, `category` | non | affichés dans l'onglet Paquets |
| `enabledByDefault` | non | activé à la première installation (paquets intégrés) |
| `ignorePrefixes` | non | débuts ignorés à la saisie, typiquement les articles |
| `timeline` | non | pour des événements datés : affiche le paquet en chronologie (voir plus bas) |
| `templates`, `items` | oui | voir ci-dessous |

## Modèles (`templates`)

| Champ | Rôle |
|---|---|
| `id` | unique dans le paquet ; ne le changez plus ensuite |
| `prompt` | la question |
| `answer` | la réponse attendue |
| `info` | texte affiché après la réponse (contexte) |
| `hook` | repère mnémotechnique, affiché à la découverte de la carte puis après chaque réponse |
| `mode` | `auto` (défaut) : QCM tant que la carte est jeune, saisie ensuite ; `choice` : toujours QCM (réponses longues) ; `input` : toujours saisie |
| `keyboard` | `text` (défaut) ou `number` |
| `label` | nom du modèle |
| `largePrompt` | `true` : question affichée en très grand (un drapeau emoji, un symbole) |
| `largeAnswer` | `true` : réponses du QCM affichées en très grand |
| `distractorsFrom` | nom d'un champ (continent, région, siècle…) : les mauvaises réponses du QCM sont tirées d'abord parmi les éléments ayant la même valeur, pour qu'on ne devine pas par élimination |

## Chronologie (`timeline`)

```json
"timeline": { "year": "annee", "yearLabel": "annee_txt", "title": "evenement", "detail": "contexte" }
```

Chaque valeur est le nom d'un champ des éléments. `year` (obligatoire) contient l'année en nombre
entier, négatif avant J.-C. ; `yearLabel` est affiché à sa place s'il existe ; `title` (obligatoire)
est l'événement ; `detail` le complète. Un élément sans année valide n'apparaît pas dans la
chronologie.

## Éléments (`items`)

Chaque élément est un objet de chaînes avec un `id` unique. Pour accepter plusieurs réponses,
séparez-les par `|` : `"capitale": "Washington|Washington D.C."` (la première est celle affichée).
Un élément auquel il manque un champ utilisé par un modèle ne produit pas cette carte.

## Vérification des réponses

Casse, ponctuation, tirets et espaces ne comptent pas. Un accent manquant ou une faute de frappe
(sur un mot de 5 lettres ou plus) est accepté mais compté « difficile ». Après une erreur, le
bouton « J'avais bon » corrige un refus injustifié.

## Distracteurs des QCM

Ils sont tirés parmi les réponses des autres éléments, pour le même modèle, de préférence dans le
même groupe si le modèle a un `distractorsFrom`. Sinon, si toutes les réponses
sont des nombres (des années par exemple), les plus proches sont choisis. Prévoyez donc au moins
4 éléments par paquet, et des réponses distinctes pour les modèles en QCM.

## Ajouter un paquet intégré

Déposez le fichier dans `app/src/main/assets/packs/`. Le test `bundledPacksAreValid` vérifie
chaque paquet intégré à chaque `./gradlew testDebugUnitTest`.

## Partager des paquets sur GitHub

Déposez vos fichiers `.json` dans un dépôt **public**, à la racine ou dans un dossier `packs/`.
Dans l'appli, Paquets → Depuis GitHub, puis saisissez l'une de ces adresses :

- `propriétaire/dépôt` : fichiers JSON à la racine, sinon ceux du dossier `packs/` ;
- `https://github.com/propriétaire/dépôt/tree/main/un/dossier` : un dossier précis ;
- `https://github.com/propriétaire/dépôt/blob/main/paquet.json` : un seul fichier.

L'appli liste les paquets trouvés, signale ceux qui sont invalides et ceux qui sont déjà installés
(ils seront mis à jour : la progression est conservée tant que les `id` des éléments et des modèles
ne changent pas). L'API GitHub limite les requêtes anonymes à 60 par heure.
