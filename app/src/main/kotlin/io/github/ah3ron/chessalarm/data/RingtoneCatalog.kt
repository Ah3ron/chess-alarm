package io.github.ah3ron.chessalarm.data

import androidx.annotation.RawRes
import io.github.ah3ron.chessalarm.R

/**
 * Bundled classical ringtones: 45-second excerpts of freely licensed
 * recordings (public domain, CC0, CC BY / CC BY-SA) — see README credits.
 */
enum class RingtoneCatalog(
    val id: String,
    val title: String,
    @RawRes val resId: Int,
) {
    CAN_CAN("can_can", "Offenbach - Can Can", R.raw.ringtone_cancan),
    VIVALDI_WINTER("vivaldi_winter", "Vivaldi - The 4 Seasons 'Winter'", R.raw.ringtone_winter),
    GRIEG_MORNING("grieg_morning", "Grieg - Morning Mood", R.raw.ringtone_morning),
    TCHAIKOVSKY_WALTZ("tchaikovsky_waltz", "Tchaikovsky - Waltz of the Flowers", R.raw.ringtone_waltz),
    CHOPIN_NOCTURNE("chopin_nocturne", "Chopin - Nocturne Op.9 No.2", R.raw.ringtone_nocturne),
    BIZET_CARMEN("bizet_carmen", "Bizet - Carmen overture", R.raw.ringtone_carmen),
    VERDI_REQUIEM("verdi_requiem", "Verdi - Requiem", R.raw.ringtone_diesirae),
    STRAUSS_SUNRISE("strauss_sunrise", "Strauss - Sunrise (Also sprach Zarathustra)", R.raw.ringtone_zarathustra),
    ;

    companion object {
        val default = GRIEG_MORNING

        fun byId(id: String): RingtoneCatalog? = entries.firstOrNull { it.id == id }

        fun byIdOrDefault(id: String): RingtoneCatalog = byId(id) ?: default
    }
}
