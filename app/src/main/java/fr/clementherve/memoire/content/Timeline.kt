package fr.clementherve.memoire.content

/** One line of a pack's detail screen: a dated event when [year] is set, else a question. */
data class PackEntry(
    val itemKey: String,
    val year: Int?,
    /** The year as displayed, or null when the pack has no timeline. */
    val yearLabel: String?,
    val title: String,
    val detail: String?,
    val hook: String?,
)

object PackEntries {
    /** The dated events of a pack in chronological order, empty if it has no [Pack.timeline]. */
    fun timeline(pack: Pack, cards: List<Card>): List<PackEntry> {
        val fields = pack.timeline ?: return emptyList()
        val hooks = hooks(cards)
        return pack.items.mapNotNull { item ->
            val key = "${pack.id}/${item["id"] ?: return@mapNotNull null}"
            val year = item[fields.year]?.trim()?.toIntOrNull() ?: return@mapNotNull null
            PackEntry(
                itemKey = key,
                year = year,
                yearLabel = fields.yearLabel?.let { item[it] }?.takeIf { it.isNotBlank() } ?: "$year",
                title = item[fields.title]?.takeIf { it.isNotBlank() } ?: return@mapNotNull null,
                detail = fields.detail?.let { item[it] }?.takeIf { it.isNotBlank() },
                hook = hooks[key],
            )
        }.sortedBy { it.year }
    }

    /** One entry per item, in the order of the pack, showing its first card and the answer. */
    fun list(cards: List<Card>): List<PackEntry> {
        val hooks = hooks(cards)
        return cards.distinctBy { it.itemKey }.map {
            PackEntry(it.itemKey, null, null, it.prompt, it.displayAnswer, hooks[it.itemKey])
        }
    }

    private fun hooks(cards: List<Card>): Map<String, String> =
        cards.mapNotNull { c -> c.hook?.let { c.itemKey to it } }.toMap()
}
