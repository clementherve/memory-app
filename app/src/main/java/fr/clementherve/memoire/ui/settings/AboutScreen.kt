package fr.clementherve.memoire.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private val sections = listOf(
    "Ce que fait cette application" to
        "Chaque séance combine trois choses. La répétition espacée (algorithme FSRS) fait revenir " +
        "chaque carte juste avant que vous ne l'oubliiez, et vous oblige à chercher la réponse plutôt " +
        "qu'à la relire. Une liste de mots, apprise au début et rappelée à la fin, exerce la mémoire " +
        "épisodique et permet de pratiquer les techniques d'images mentales. Un exercice de mémoire " +
        "de travail (empans) sert d'échauffement et de mesure.",
    "Ce qu'il faut en attendre" to
        "La répétition espacée et le rappel actif sont les deux techniques d'apprentissage les mieux " +
        "établies (Dunlosky et al., 2013) : vous retiendrez durablement ce que vous apprenez ici. " +
        "Les exercices de mémoire de travail, eux, améliorent surtout… les exercices eux-mêmes : les " +
        "méta-analyses ne trouvent pas de transfert solide vers la mémoire de tous les jours " +
        "(Melby-Lervåg, Redick & Hulme, 2016 ; Simons et al., 2016). Ils sont donc courts et désactivables.",
    "Ce qui protège le plus la mémoire" to
        "L'activité physique régulière, le sommeil, une vie sociale active, apprendre des choses " +
        "nouvelles et exigeantes, et traiter les facteurs de risque (audition, tension, diabète). " +
        "Selon la Commission Lancet (2024), environ 45 % des démences seraient liées à 14 facteurs " +
        "modifiables.",
    "Références" to
        "• Cepeda et al. (2006). Distributed practice in verbal recall tasks. Psychological Bulletin.\n" +
        "• Roediger & Karpicke (2006). Test-enhanced learning. Psychological Science.\n" +
        "• Dunlosky et al. (2013). Improving students' learning with effective learning techniques. PSPI.\n" +
        "• Dresler et al. (2017). Mnemonic training reshapes brain networks to support superior memory. Neuron.\n" +
        "• Simons et al. (2016). Do \"brain-training\" programs work? PSPI.\n" +
        "• Melby-Lervåg, Redick & Hulme (2016). Working memory training does not improve performance " +
        "on measures of intelligence or other measures of \"far transfer\". Perspectives on Psychological Science.\n" +
        "• Erickson et al. (2011). Exercise training increases size of hippocampus and improves memory. PNAS.\n" +
        "• Park et al. (2014). The impact of sustained engagement on cognitive function in older adults. Psychological Science.\n" +
        "• Livingston et al. (2024). Dementia prevention, intervention, and care: 2024 report of the Lancet standing Commission.\n" +
        "• Ye et al. FSRS, Free Spaced Repetition Scheduler (open-spaced-repetition).",
)

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour") }
            Text("À propos", style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            sections.forEach { (title, body) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
