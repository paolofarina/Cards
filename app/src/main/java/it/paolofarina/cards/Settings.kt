package it.paolofarina.cards

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue

const val DEFAULT_HALF_LIFE_DAYS = 14

/** Scelte offerte per il peso dell'uso passato: giorni ed etichetta. */
val HALF_LIFE_OPTIONS: List<Pair<Int, String>> = listOf(
    7 to "Breve: conta soprattutto l'ultima settimana",
    14 to "Medio: contano le ultime due settimane",
    30 to "Lungo: conta l'ultimo mese",
)

/** Impostazioni dell'app, salvate nelle preferenze di Android. */
class Settings(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Ogni quanti giorni si dimezza il punteggio d'uso di una tessera. */
    var halfLifeDays by mutableIntStateOf(prefs.getInt(KEY_HALF_LIFE, DEFAULT_HALF_LIFE_DAYS))
        private set

    fun updateHalfLife(days: Int) {
        halfLifeDays = days
        prefs.edit().putInt(KEY_HALF_LIFE, days).apply()
    }

    private companion object {
        const val KEY_HALF_LIFE = "halfLifeDays"
    }
}
