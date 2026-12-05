package fr.clementherve.memoire

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import fr.clementherve.memoire.ui.AppNav
import fr.clementherve.memoire.ui.theme.MemoireTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MemoireApp
        setContent {
            MemoireTheme {
                AppNav(app)
            }
        }
    }
}
