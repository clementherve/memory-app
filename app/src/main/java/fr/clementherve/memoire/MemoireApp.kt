package fr.clementherve.memoire

import android.app.Application
import fr.clementherve.memoire.content.PackRepository
import fr.clementherve.memoire.data.Database
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.data.SettingsStore
import fr.clementherve.memoire.reminder.Reminder
import fr.clementherve.memoire.update.Updater

class MemoireApp : Application() {
    lateinit var repository: Repository
        private set
    lateinit var updater: Updater
        private set

    /** Concrete nouns used by the delayed-recall exercise, in the app language (English if unsupported). */
    fun words(): List<String> {
        val language = resources.configuration.locales[0].language
        val file = if (language in setOf("fr", "en", "es")) "words_$language.txt" else "words_en.txt"
        return assets.open(file).bufferedReader().readLines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    override fun onCreate() {
        super.onCreate()
        repository = Repository(Database(this), PackRepository(this), SettingsStore(this))
        Reminder.createChannel(this)
        updater = Updater(this)
    }
}
