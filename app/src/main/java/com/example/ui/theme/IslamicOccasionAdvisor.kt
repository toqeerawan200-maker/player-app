package com.example.ui.theme

import android.icu.util.Calendar
import android.icu.util.IslamicCalendar
import androidx.compose.runtime.Immutable

/**
 * Result from inspecting today's Islamic (Umm al-Qura) calendar date.
 * Suggestions are always optional and shown as a dismissible banner.
 */
@Immutable
data class IslamicOccasionSuggestion(
    val themeId: AppThemeId,
    val label: String,
    val reason: String,
    val dismissalKey: String,
)

/**
 * Reads Android's built-in ICU Umm al-Qura [IslamicCalendar] (API 24+) to suggest
 * a matching occasion skin during Ramadan, Laylat al-Qadr odd nights, Eid days,
 * Hajj/Arafah, or Fridays. Never forces a theme change or makes network calls.
 */
object IslamicOccasionAdvisor {

    fun currentSuggestion(nowMillis: Long = System.currentTimeMillis()): IslamicOccasionSuggestion? {
        return runCatching {
            val hijri = IslamicCalendar().apply {
                calculationType = IslamicCalendar.CalculationType.ISLAMIC_UMALQURA
                timeInMillis = nowMillis
            }
            val year = hijri.get(Calendar.YEAR)
            val month = hijri.get(Calendar.MONTH) // 0 = Muharram, 8 = Ramadan, 9 = Shawwal, 11 = Dhul-Hijjah
            val day = hijri.get(Calendar.DAY_OF_MONTH)
            val dayOfWeek = hijri.get(Calendar.DAY_OF_WEEK)

            when {
                // Ramadan odd nights in the last ten nights (higher priority than general Ramadan)
                month == 8 && day in setOf(21, 23, 25, 27, 29) -> IslamicOccasionSuggestion(
                    themeId = AppThemeId.LAYLAT_AL_QADR,
                    label = "Laylat al-Qadr",
                    reason = "Ramadan $day — switch to a tranquil midnight blue skin?",
                    dismissalKey = "laylat_$year-$month-$day",
                )

                // Ramadan (whole month)
                month == 8 -> IslamicOccasionSuggestion(
                    themeId = AppThemeId.RAMADAN_NIGHTS,
                    label = "Ramadan Nights",
                    reason = "Ramadan $day — try the deep indigo & lantern skin?",
                    dismissalKey = "ramadan_$year-$month",
                )

                // Eid ul-Fitr (1–3 Shawwal)
                month == 9 && day in 1..3 -> IslamicOccasionSuggestion(
                    themeId = AppThemeId.EID_UL_FITR,
                    label = "Eid ul-Fitr",
                    reason = "Eid Mubarak — brighten your app with emerald & gold?",
                    dismissalKey = "eid_fitr_$year",
                )

                // Day of Tarwiyah & Arafah (8–9 Dhul-Hijjah)
                month == 11 && day in 8..9 -> IslamicOccasionSuggestion(
                    themeId = AppThemeId.HAJJ_ARAFAH,
                    label = "Hajj & Arafah",
                    reason = "Dhul-Hijjah $day — switch to the calm white, sand & gold skin?",
                    dismissalKey = "hajj_$year",
                )

                // Eid ul-Adha (10–13 Dhul-Hijjah)
                month == 11 && day in 10..13 -> IslamicOccasionSuggestion(
                    themeId = AppThemeId.EID_UL_ADHA,
                    label = "Eid ul-Adha",
                    reason = "Eid Mubarak — try the warm crimson, gold & cream skin?",
                    dismissalKey = "eid_adha_$year",
                )

                // Early Dhul-Hijjah (1–7)
                month == 11 && day in 1..7 -> IslamicOccasionSuggestion(
                    themeId = AppThemeId.HAJJ_ARAFAH,
                    label = "Hajj & Arafah",
                    reason = "Dhul-Hijjah $day — try the minimal sand & Kaaba gold skin?",
                    dismissalKey = "dhul_hijjah_$year",
                )

                // Fridays (Jumu'ah)
                dayOfWeek == Calendar.FRIDAY -> IslamicOccasionSuggestion(
                    themeId = AppThemeId.JUMUAH_MUBARAK,
                    label = "Jumu'ah Mubarak",
                    reason = "Friday — switch to the serene green & white skin?",
                    dismissalKey = "jumuah_$year-$month-$day",
                )

                else -> null
            }
        }.getOrNull()
    }
}
