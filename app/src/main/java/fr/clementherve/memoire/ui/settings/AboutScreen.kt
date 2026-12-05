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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fr.clementherve.memoire.R

private val sections = listOf(
    R.string.about_what_title to R.string.about_what_text,
    R.string.about_expect_title to R.string.about_expect_text,
    R.string.about_protect_title to R.string.about_protect_text,
)

/** Scientific references, left in their original language. */
private const val REFERENCES =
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
        "• Ye et al. FSRS, Free Spaced Repetition Scheduler (open-spaced-repetition)."

@Composable
fun AboutScreen(onBack: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
            }
            Text(stringResource(R.string.about_title), style = MaterialTheme.typography.titleLarge)
        }
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            (sections.map { (t, b) -> stringResource(t) to stringResource(b) } +
                (stringResource(R.string.about_refs_title) to REFERENCES)).forEach { (title, body) ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(body, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}
