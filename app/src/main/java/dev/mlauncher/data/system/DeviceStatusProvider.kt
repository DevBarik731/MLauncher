package dev.mlauncher.data.system

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Immutable
data class BatteryStatus(
    val levelPercent: Int = 100,
    val isCharging: Boolean = false,
)

/**
 * Pure date and time-of-day formatting helpers matching the lowercase home screen typography.
 */
object HomeDateFormatter {

    fun ordinalDay(dayOfMonth: Int): String {
        val mod100 = dayOfMonth % 100
        val suffix = if (mod100 in 11..13) {
            "th"
        } else {
            when (dayOfMonth % 10) {
                1 -> "st"
                2 -> "nd"
                3 -> "rd"
                else -> "th"
            }
        }
        return "$dayOfMonth$suffix"
    }

    fun formatHeroDate(
        date: LocalDate,
        locale: Locale = Locale.getDefault(),
    ): Pair<String, String> {
        val weekday = date.dayOfWeek
            .getDisplayName(TextStyle.FULL, locale)
            .lowercase(locale)
        val month = date.month
            .getDisplayName(TextStyle.FULL, locale)
            .lowercase(locale)
        val fullDate = "${ordinalDay(date.dayOfMonth)} $month, ${date.year}."
        return weekday to fullDate
    }
}

class DeviceStatusProvider(private val context: Context) {

    fun observeBatteryStatus(): Flow<BatteryStatus> = callbackFlow {
        fun parseIntent(intent: Intent?): BatteryStatus? {
            if (intent == null) return null
            val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            val percent = if (level >= 0 && scale > 0) {
                ((level * 100f) / scale).toInt().coerceIn(0, 100)
            } else {
                100
            }
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                status == BatteryManager.BATTERY_STATUS_FULL
            return BatteryStatus(levelPercent = percent, isCharging = charging)
        }

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                parseIntent(intent)?.let { trySend(it) }
            }
        }

        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val sticky = ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED,
        )
        parseIntent(sticky)?.let { trySend(it) }

        awaitClose {
            context.unregisterReceiver(receiver)
        }
    }.distinctUntilChanged()
}
