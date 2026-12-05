package fr.clementherve.memoire.ui.home

import java.time.LocalDate

data class Tip(val title: String, val text: String)

/** One evidence-based tip per day, shown on the home screen. */
object Tips {
    val all = listOf(
        Tip(
            "Se tester plutôt que relire",
            "Chercher une réponse dans sa mémoire la renforce bien plus que relire la fiche : " +
                "c'est l'effet de test (Roediger & Karpicke, 2006).",
        ),
        Tip(
            "Espacer les révisions",
            "Revoir une information juste avant de l'oublier, à intervalles croissants, " +
                "est la méthode la plus efficace connue pour retenir à long terme (Cepeda et al., 2006).",
        ),
        Tip(
            "Bouger pour son hippocampe",
            "Un an de marche rapide, 40 minutes trois fois par semaine, a augmenté le volume de " +
                "l'hippocampe d'environ 2 % chez des adultes âgés (Erickson et al., 2011).",
        ),
        Tip(
            "Dormir pour consolider",
            "Pendant le sommeil, le cerveau rejoue et consolide ce qui a été appris dans la journée. " +
                "Une séance le soir, suivie d'une bonne nuit, retient mieux.",
        ),
        Tip(
            "Créer des images",
            "Pour la liste de mots, inventez une histoire absurde et visuelle qui les relie : " +
                "les images bizarres se retiennent mieux que les mots abstraits.",
        ),
        Tip(
            "Le palais de mémoire",
            "Placez mentalement chaque élément le long d'un trajet que vous connaissez bien. " +
                "Six semaines d'entraînement suffisent à doubler ses performances (Dresler et al., 2017).",
        ),
        Tip(
            "Apprendre quelque chose de neuf",
            "Apprendre une compétence exigeante (langue, instrument, photo) améliore davantage la " +
                "mémoire que des activités familières (Park et al., 2014).",
        ),
        Tip(
            "Entendre bien, retenir mieux",
            "La perte d'audition non traitée est l'un des principaux facteurs de risque modifiables " +
                "de déclin cognitif (Commission Lancet, 2024).",
        ),
        Tip(
            "La régularité avant la durée",
            "Dix minutes chaque jour valent mieux qu'une heure le dimanche : l'espacement fait le " +
                "travail entre les séances.",
        ),
        Tip(
            "Les liens sociaux comptent",
            "Les conversations sont un exercice cognitif complet : attention, mémoire, langage. " +
                "L'isolement social est un facteur de risque de déclin cognitif.",
        ),
    )

    fun ofTheDay(date: LocalDate): Tip = all[Math.floorMod(date.toEpochDay(), all.size.toLong()).toInt()]
}
