package fr.clementherve.memoire.ui.home

import androidx.annotation.StringRes
import fr.clementherve.memoire.R
import java.time.LocalDate

data class Tip(@StringRes val title: Int, @StringRes val text: Int)

/** One evidence-based tip per day, shown on the home screen. */
object Tips {
    val all = listOf(
        Tip(R.string.tip_1_title, R.string.tip_1_text),
        Tip(R.string.tip_2_title, R.string.tip_2_text),
        Tip(R.string.tip_3_title, R.string.tip_3_text),
        Tip(R.string.tip_4_title, R.string.tip_4_text),
        Tip(R.string.tip_5_title, R.string.tip_5_text),
        Tip(R.string.tip_6_title, R.string.tip_6_text),
        Tip(R.string.tip_7_title, R.string.tip_7_text),
        Tip(R.string.tip_8_title, R.string.tip_8_text),
        Tip(R.string.tip_9_title, R.string.tip_9_text),
        Tip(R.string.tip_10_title, R.string.tip_10_text),
    )

    fun ofTheDay(date: LocalDate): Tip = all[Math.floorMod(date.toEpochDay(), all.size.toLong()).toInt()]
}
