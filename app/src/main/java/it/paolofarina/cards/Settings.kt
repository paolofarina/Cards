package it.paolofarina.cards

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

const val DEFAULT_HALF_LIFE_DAYS = 14

/** Scelte offerte per il peso dell'uso passato: giorni ed etichetta. */
val HALF_LIFE_OPTIONS: List<Pair<Int, String>> = listOf(
    7 to "Breve: conta soprattutto l'ultima settimana",
    14 to "Medio: contano le ultime due settimane",
    30 to "Lungo: conta l'ultimo mese",
)

/** Impostazioni dell'app, salvate nelle preferenze di Android. */
class Settings private constructor(context: Context) {

    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    /** Ogni quanti giorni si dimezza il punteggio d'uso di una tessera. */
    var halfLifeDays by mutableIntStateOf(prefs.getInt(KEY_HALF_LIFE, DEFAULT_HALF_LIFE_DAYS))
        private set

    /** Se scaricare e mostrare i loghi dei negozi. */
    var logosEnabled by mutableStateOf(prefs.getBoolean(KEY_LOGOS, true))
        private set

    /** Quando è riuscito l'ultimo controllo degli aggiornamenti. 0 se mai. */
    var lastUpdateCheck: Long = prefs.getLong(KEY_LAST_CHECK, 0L)
        private set

    /** Versione più recente di quella installata, se l'ultimo controllo ne ha trovata una. */
    var availableUpdate by mutableStateOf(loadUpdate())
        private set

    fun updateHalfLife(days: Int) {
        halfLifeDays = days
        prefs.edit().putInt(KEY_HALF_LIFE, days).apply()
    }

    fun updateLogosEnabled(enabled: Boolean) {
        logosEnabled = enabled
        prefs.edit().putBoolean(KEY_LOGOS, enabled).apply()
    }

    fun saveUpdateCheck(now: Long, update: UpdateInfo?) {
        lastUpdateCheck = now
        availableUpdate = update
        prefs.edit()
            .putLong(KEY_LAST_CHECK, now)
            .putInt(KEY_UPDATE_CODE, update?.versionCode ?: 0)
            .putString(KEY_UPDATE_NAME, update?.versionName)
            .putString(KEY_UPDATE_URL, update?.url)
            .apply()
    }

    /** Dopo un aggiornamento l'avviso ricordato non serve più. */
    fun dropUpdateIfInstalled(installedCode: Int) {
        val update = availableUpdate ?: return
        if (update.versionCode <= installedCode) {
            availableUpdate = null
            prefs.edit()
                .remove(KEY_UPDATE_CODE)
                .remove(KEY_UPDATE_NAME)
                .remove(KEY_UPDATE_URL)
                .apply()
        }
    }

    private fun loadUpdate(): UpdateInfo? {
        val code = prefs.getInt(KEY_UPDATE_CODE, 0)
        val name = prefs.getString(KEY_UPDATE_NAME, null)
        val url = prefs.getString(KEY_UPDATE_URL, null)
        return if (code > 0 && name != null && url != null) UpdateInfo(code, name, url) else null
    }

    companion object {
        private const val KEY_HALF_LIFE = "halfLifeDays"
        private const val KEY_LOGOS = "logosEnabled"
        private const val KEY_LAST_CHECK = "lastUpdateCheck"
        private const val KEY_UPDATE_CODE = "updateVersionCode"
        private const val KEY_UPDATE_NAME = "updateVersionName"
        private const val KEY_UPDATE_URL = "updateUrl"

        @Volatile
        private var instance: Settings? = null

        /** Un'unica istanza per tutta l'app, come per l'elenco delle tessere. */
        fun shared(context: Context): Settings =
            instance ?: synchronized(this) {
                instance ?: Settings(context.applicationContext).also { instance = it }
            }
    }
}
