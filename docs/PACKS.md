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
| `templates`, `items` | oui | voir ci-dessous |

## Modèles (`templates`)

| Champ | Rôle |
|---|---|
| `id` | unique dans le paquet ; ne le changez plus ensuite |
| `prompt` | la question |
| `answer` | la réponse attendue |
| `info` | texte affiché après la réponse (contexte, moyen mnémotechnique) |
| `mode` | `auto` (défaut) : QCM tant que la carte est jeune, saisie ensuite ; `choice` : toujours QCM (réponses longues) ; `input` : toujours saisie |
| `keyboard` | `text` (défaut) ou `number` |
| `label` | nom du modèle |

## Éléments (`items`)

Chaque élément est un objet de chaînes avec un `id` unique. Pour accepter plusieurs réponses,
séparez-les par `|` : `"capitale": "Washington|Washington D.C."` (la première est celle affichée).
Un élément auquel il manque un champ utilisé par un modèle ne produit pas cette carte.

## Vérification des réponses

Casse, ponctuation, tirets et espaces ne comptent pas. Un accent manquant ou une faute de frappe
(sur un mot de 5 lettres ou plus) est accepté mais compté « difficile ». Après une erreur, le
bouton « J'avais bon » corrige un refus injustifié.

## Distracteurs des QCM

Ils sont tirés parmi les réponses des autres éléments, pour le même modèle. Si toutes les réponses
sont des nombres (des années par exemple), les plus proches sont choisis. Prévoyez donc au moins
4 éléments par paquet, et des réponses distinctes pour les modèles en QCM.

## Ajouter un paquet intégré

Déposez le fichier dans `app/src/main/assets/packs/`. Le test `bundledPacksAreValid` vérifie
chaque paquet intégré à chaque `./gradlew testDebugUnitTest`.
