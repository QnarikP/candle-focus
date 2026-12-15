package com.candlefocus.app.data

import android.content.Context
import androidx.core.content.edit
import com.candlefocus.core.candle.Ambience
import com.candlefocus.core.candle.CandleCatalog
import com.candlefocus.core.data.Codec
import com.candlefocus.core.rewards.Wallet
import com.candlefocus.core.session.ActiveSession
import com.candlefocus.core.session.Session
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the app remembers. Immutable; every change produces a new copy. */
data class AppState(
    val sessions: List<Session> = emptyList(),
    val wallet: Wallet = Wallet(),
    val owned: Set<String> = CandleCatalog.starterIds,
    val candleId: String = CandleCatalog.default.id,
    val strict: Boolean = false,
    val graceSeconds: Int = ActiveSession.DEFAULT_GRACE_SECONDS,
    /** null = play the sound that matches the candle. */
    val ambience: Ambience? = null,
    val weeklyGoalMinutes: Int = 600,
    val keepScreenOn: Boolean = true,
    val active: ActiveSession? = null,
    val accountName: String? = null,
    val accountEmail: String? = null,
)

/**
 * Local storage in SharedPreferences (small and simple for the first version).
 * Sessions are kept as text lines (see [Codec]); a few thousand sessions are well under 1 MB.
 * Move to Room and add cloud sync when accounts get a backend.
 */
class Store(context: Context) {
    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
    /** Not backed up: the running session and the signed-in account belong to this phone only. */
    private val device = context.getSharedPreferences(DEVICE_FILE, Context.MODE_PRIVATE)
    private val _state = MutableStateFlow(read())
    val state: StateFlow<AppState> = _state.asStateFlow()

    private fun read(): AppState = AppState(
        sessions = Codec.decodeSessions(prefs.getString(K_SESSIONS, "") ?: ""),
        wallet = Wallet(prefs.getInt(K_EARNED, 0), prefs.getInt(K_SPENT, 0)),
        owned = (prefs.getStringSet(K_OWNED, null) ?: emptySet()) + CandleCatalog.starterIds,
        candleId = CandleCatalog.byId(prefs.getString(K_CANDLE, null)).id,
        strict = prefs.getBoolean(K_STRICT, false),
        graceSeconds = prefs.getInt(K_GRACE, ActiveSession.DEFAULT_GRACE_SECONDS).coerceIn(5, 120),
        ambience = prefs.getString(K_AMBIENCE, null)?.let { n -> Ambience.entries.firstOrNull { it.name == n } },
        weeklyGoalMinutes = prefs.getInt(K_GOAL, 600).coerceIn(60, 6000),
        keepScreenOn = prefs.getBoolean(K_SCREEN, true),
        active = Codec.decodeActive(device.getString(K_ACTIVE, null)),
        accountName = device.getString(K_NAME, null),
        accountEmail = device.getString(K_EMAIL, null),
    )

    @Synchronized
    fun update(change: (AppState) -> AppState): AppState {
        val old = _state.value
        val new = change(old)
        if (new == old) return old
        prefs.edit {
            if (new.sessions !== old.sessions) putString(K_SESSIONS, Codec.encodeSessions(new.sessions))
            putInt(K_EARNED, new.wallet.earned)
            putInt(K_SPENT, new.wallet.spent)
            putStringSet(K_OWNED, new.owned)
            putString(K_CANDLE, new.candleId)
            putBoolean(K_STRICT, new.strict)
            putInt(K_GRACE, new.graceSeconds)
            putString(K_AMBIENCE, new.ambience?.name)
            putInt(K_GOAL, new.weeklyGoalMinutes)
            putBoolean(K_SCREEN, new.keepScreenOn)
        }
        device.edit {
            putString(K_ACTIVE, new.active?.let { Codec.encodeActive(it) })
            putString(K_NAME, new.accountName)
            putString(K_EMAIL, new.accountEmail)
        }
        _state.value = new
        return new
    }

    fun clearAll() {
        prefs.edit { clear() }
        device.edit { clear() }
        _state.value = AppState()
    }

    companion object {
        /** Also named in res/xml backup rules: keep them in sync. */
        const val FILE = "candlefocus"
        const val DEVICE_FILE = "candlefocus_device"
        private const val K_SESSIONS = "sessions"
        private const val K_EARNED = "earned"
        private const val K_SPENT = "spent"
        private const val K_OWNED = "owned"
        private const val K_CANDLE = "candle"
        private const val K_STRICT = "strict"
        private const val K_GRACE = "grace"
        private const val K_AMBIENCE = "ambience"
        private const val K_GOAL = "weekly_goal"
        private const val K_SCREEN = "keep_screen_on"
        private const val K_ACTIVE = "active"
        private const val K_NAME = "account_name"
        private const val K_EMAIL = "account_email"
    }
}
