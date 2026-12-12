package io.github.ah3ron.chessalarm.data

import androidx.annotation.RawRes
import io.github.ah3ron.chessalarm.R

/**
 * Bundled classical ringtones: CC0 piano recordings by Kimiko Ishizaka
 * (Open Goldberg Variations / Open Well-Tempered Clavier).
 */
enum class RingtoneCatalog(
    val id: String,
    val title: String,
    @RawRes val resId: Int,
) {
    GOLDBERG_ARIA("goldberg_aria", "Goldberg Aria", R.raw.goldberg_aria),
    GOLDBERG_VARIATION_1("goldberg_variation_1", "Goldberg Variation 1", R.raw.goldberg_variation_1),
    GOLDBERG_CANON("goldberg_canon", "Goldberg Canon", R.raw.goldberg_canon),
    PRELUDE_C_MAJOR("prelude_c_major", "Prelude in C", R.raw.prelude_c_major),
    ;

    companion object {
        val default = GOLDBERG_ARIA

        fun byId(id: String): RingtoneCatalog? = entries.firstOrNull { it.id == id }

        fun byIdOrDefault(id: String): RingtoneCatalog = byId(id) ?: default
    }
}
