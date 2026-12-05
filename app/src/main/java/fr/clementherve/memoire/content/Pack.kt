package fr.clementherve.memoire.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A pack of knowledge to learn (départements, dates, vocabulary…), stored as JSON.
 *
 * A pack is a table: [items] are its rows, each a map of field name to value with a unique "id".
 * [templates] turn every row into cards by substituting `{field}` placeholders. Adding a domain
 * means writing one JSON file: see docs/PACKS.md.
 */
@Serializable
data class Pack(
    val id: String,
    val title: String,
    val description: String = "",
    val category: String = "",
    val version: Int = 1,
    /** Whether the pack is enabled on a fresh install. */
    val enabledByDefault: Boolean = false,
    /** Prefixes ignored when checking typed answers, e.g. articles ("le ", "la ", "el "…). */
    val ignorePrefixes: List<String> = emptyList(),
    val templates: List<CardTemplate>,
    val items: List<Map<String, String>>,
)

@Serializable
data class CardTemplate(
    val id: String,
    /** Question shown to the user, with `{field}` placeholders. */
    val prompt: String,
    /** Expected answer. Alternatives accepted when typing are separated by "|" in the item value. */
    val answer: String,
    /** Optional extra text shown after answering (context, mnemonic…). */
    val info: String? = null,
    val mode: AnswerMode = AnswerMode.AUTO,
    val keyboard: Keyboard = Keyboard.TEXT,
    /** Label shown in the pack screen. Defaults to the id. */
    val label: String? = null,
)

@Serializable
enum class AnswerMode {
    /** Multiple choice while the card is young, then typed recall (harder, so more effective). */
    @SerialName("auto") AUTO,
    /** Always multiple choice, for answers too long to type. */
    @SerialName("choice") CHOICE,
    /** Always typed. */
    @SerialName("input") INPUT,
}

@Serializable
enum class Keyboard {
    @SerialName("text") TEXT,
    @SerialName("number") NUMBER,
}

/** One question to learn: an item of a pack rendered through one template. */
data class Card(
    val id: String,
    val packId: String,
    val itemId: String,
    val templateId: String,
    val prompt: String,
    /** Accepted answers; the first is the canonical one, shown after answering. */
    val answers: List<String>,
    val info: String?,
    val mode: AnswerMode,
    val keyboard: Keyboard,
    /** Position of the card in its pack, which sets the order new cards are introduced in. */
    val order: Int,
) {
    val displayAnswer: String get() = answers.first()
}

object CardFactory {
    private val placeholder = Regex("\\{([A-Za-z0-9_]+)\\}")

    /** All the cards of a pack. Items missing a field a template needs give no card for it. */
    fun cards(pack: Pack): List<Card> {
        val cards = ArrayList<Card>(pack.items.size * pack.templates.size)
        pack.items.forEachIndexed { index, item ->
            val itemId = item["id"] ?: return@forEachIndexed
            pack.templates.forEach { template ->
                val prompt = render(template.prompt, item) ?: return@forEach
                val answer = render(template.answer, item) ?: return@forEach
                val answers = answer.split('|').map { it.trim() }.filter { it.isNotEmpty() }
                if (answers.isEmpty()) return@forEach
                cards += Card(
                    id = cardId(pack.id, itemId, template.id),
                    packId = pack.id,
                    itemId = itemId,
                    templateId = template.id,
                    prompt = prompt,
                    answers = answers,
                    info = template.info?.let { render(it, item) },
                    mode = template.mode,
                    keyboard = template.keyboard,
                    // Interleave templates: item 1 / template A, item 1 / template B, item 2 / …
                    order = index * pack.templates.size + pack.templates.indexOf(template),
                )
            }
        }
        return cards
    }

    fun cardId(packId: String, itemId: String, templateId: String) = "$packId/$itemId/$templateId"

    /** Substitutes placeholders, or returns null when a field is missing or blank. */
    fun render(text: String, item: Map<String, String>): String? {
        var missing = false
        val result = placeholder.replace(text) { match ->
            val value = item[match.groupValues[1]]
            if (value.isNullOrBlank()) {
                missing = true
                ""
            } else {
                value
            }
        }
        return if (missing) null else result
    }

    /** Validation errors of a pack, empty when it is usable. */
    fun validate(pack: Pack): List<String> {
        val errors = mutableListOf<String>()
        if (pack.id.isBlank() || !pack.id.matches(Regex("[a-z0-9_-]+"))) {
            errors += "id « ${pack.id} » : lettres minuscules, chiffres, - et _ uniquement"
        }
        if (pack.templates.isEmpty()) errors += "aucun modèle de carte (templates)"
        if (pack.items.isEmpty()) errors += "aucun élément (items)"
        val ids = pack.items.mapNotNull { it["id"] }
        if (ids.size != pack.items.size) errors += "chaque élément doit avoir un champ \"id\""
        if (ids.toSet().size != ids.size) errors += "des \"id\" d'éléments sont en double"
        val templateIds = pack.templates.map { it.id }
        if (templateIds.toSet().size != templateIds.size) errors += "des \"id\" de modèles sont en double"
        if (errors.isEmpty() && cards(pack).isEmpty()) errors += "aucune carte ne peut être générée"
        return errors
    }
}
