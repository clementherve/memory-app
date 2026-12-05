package fr.clementherve.memoire

import android.app.Application
import fr.clementherve.memoire.content.PackRepository
import fr.clementherve.memoire.data.Database
import fr.clementherve.memoire.data.Repository
import fr.clementherve.memoire.data.SettingsStore
import fr.clementherve.memoire.reminder.Reminder

class MemoireApp : Application() {
    lateinit var repository: Repository
        private set

    /** Concrete nouns used by the delayed-recall exercise. */
    val words: List<String> by lazy {
        assets.open("words_fr.txt").bufferedReader().readLines().map { it.trim() }.filter { it.isNotEmpty() }
    }

    override fun onCreate() {
        super.onCreate()
        repository = Repository(Database(this), PackRepository(this), SettingsStore(this))
        Reminder.createChannel(this)
    }
}
