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
    /** Set when the items are dated events: the pack is then shown as a timeline. */
    val timeline: TimelineFields? = null,
    val templates: List<CardTemplate>,
    val items: List<Map<String, String>>,
)

/** Names of the item fields a timeline is built from. */
@Serializable
data class TimelineFields(
    /** Field holding the year, a whole number (negative before Christ). */
    val year: String,
    /** Field shown instead of the year, e.g. "52 av. J.-C.". */
    val yearLabel: String? = null,
    val title: String,
    val detail: String? = null,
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
    /** Optional memory hook, shown when the card is introduced and after answering. */
    val hook: String? = null,
    val mode: AnswerMode = AnswerMode.AUTO,
    val keyboard: Keyboard = Keyboard.TEXT,
    /** Label shown in the pack screen. Defaults to the id. */
    val label: String? = null,
    /** Show the question in large type, e.g. a flag emoji. */
    val largePrompt: Boolean = false,
    /** Show the answers in large type, e.g. flag emojis as multiple-choice options. */
    val largeAnswer: Boolean = false,
    /**
     * Field whose value groups items (continent, region, century…): multiple-choice distractors are
     * taken from the same group first, so the right answer cannot be guessed by elimination.
     */
    val distractorsFrom: String? = null,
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
    val largePrompt: Boolean = false,
    val largeAnswer: Boolean = false,
    /** Value of the template's [CardTemplate.distractorsFrom] field for this item. */
    val group: String? = null,
    val hook: String? = null,
) {
    val displayAnswer: String get() = answers.first()

    /** Identifies the item across packs: the cards made from one item share it. */
    val itemKey: String get() = "$packId/$itemId"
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
                    largePrompt = template.largePrompt,
                    largeAnswer = template.largeAnswer,
                    group = template.distractorsFrom?.let { item[it] }?.takeIf { it.isNotBlank() },
                    hook = template.hook?.let { render(it, item) },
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
    fun validate(pack: Pack): List<PackError> {
        val errors = mutableListOf<PackError>()
        if (pack.id.isBlank() || !pack.id.matches(Regex("[a-z0-9_-]+"))) errors += PackError(PackError.Kind.BAD_ID, pack.id)
        if (pack.templates.isEmpty()) errors += PackError(PackError.Kind.NO_TEMPLATES)
        if (pack.items.isEmpty()) errors += PackError(PackError.Kind.NO_ITEMS)
        val ids = pack.items.mapNotNull { it["id"] }
        if (ids.size != pack.items.size) errors += PackError(PackError.Kind.ITEM_WITHOUT_ID)
        if (ids.toSet().size != ids.size) errors += PackError(PackError.Kind.DUPLICATE_ITEM_IDS)
        val templateIds = pack.templates.map { it.id }
        if (templateIds.toSet().size != templateIds.size) errors += PackError(PackError.Kind.DUPLICATE_TEMPLATE_IDS)
        if (errors.isEmpty() && cards(pack).isEmpty()) errors += PackError(PackError.Kind.NO_CARDS)
        return errors
    }
}

/** Why a pack cannot be used; turned into a localized message by the UI. */
data class PackError(val kind: Kind, val detail: String = "") {
    enum class Kind { UNREADABLE, BAD_ID, NO_TEMPLATES, NO_ITEMS, ITEM_WITHOUT_ID, DUPLICATE_ITEM_IDS, DUPLICATE_TEMPLATE_IDS, NO_CARDS, BUILT_IN_ID }
}

class PackException(val errors: List<PackError>) : Exception(errors.joinToString { it.kind.name + " " + it.detail })
