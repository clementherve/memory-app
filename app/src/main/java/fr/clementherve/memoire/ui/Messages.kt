package fr.clementherve.memoire.ui

import android.content.res.Resources
import fr.clementherve.memoire.R
import fr.clementherve.memoire.content.GitHubException
import fr.clementherve.memoire.content.PackError
import fr.clementherve.memoire.content.PackException
import fr.clementherve.memoire.data.BackupException

/** Localized text of the errors raised by the data layer. */
fun PackError.message(res: Resources): String = when (kind) {
    PackError.Kind.UNREADABLE -> res.getString(R.string.error_unreadable, detail)
    PackError.Kind.BAD_ID -> res.getString(R.string.error_bad_id, detail)
    PackError.Kind.NO_TEMPLATES -> res.getString(R.string.error_no_templates)
    PackError.Kind.NO_ITEMS -> res.getString(R.string.error_no_items)
    PackError.Kind.ITEM_WITHOUT_ID -> res.getString(R.string.error_item_without_id)
    PackError.Kind.DUPLICATE_ITEM_IDS -> res.getString(R.string.error_duplicate_item_ids)
    PackError.Kind.DUPLICATE_TEMPLATE_IDS -> res.getString(R.string.error_duplicate_template_ids)
    PackError.Kind.NO_CARDS -> res.getString(R.string.error_no_cards)
    PackError.Kind.BUILT_IN_ID -> res.getString(R.string.error_built_in_id, detail)
}

fun Throwable.userMessage(res: Resources): String = when (this) {
    is PackException -> errors.joinToString("\n") { it.message(res) }
    is BackupException -> res.getString(
        if (reason == BackupException.Reason.WRONG_APP) R.string.backup_wrong_app else R.string.backup_invalid,
    )
    is GitHubException -> when (reason) {
        GitHubException.Reason.BAD_ADDRESS -> res.getString(R.string.gh_error_address)
        GitHubException.Reason.NOT_FOUND -> res.getString(R.string.gh_error_not_found)
        GitHubException.Reason.RATE_LIMITED -> res.getString(R.string.gh_error_rate)
        GitHubException.Reason.NETWORK -> res.getString(R.string.gh_error_network, message.orEmpty())
    }
    else -> message ?: res.getString(R.string.import_failed)
}
