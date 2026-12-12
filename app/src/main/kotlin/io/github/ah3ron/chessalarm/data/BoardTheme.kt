package io.github.ah3ron.chessalarm.data

/** Visual theme of the chessboard squares; colors are resolved in the UI layer. */
enum class BoardTheme(
    val id: String,
    val label: String,
) {
    MATERIAL_YOU("material", "Material"),
    CLASSIC("classic", "Classic"),
    DARK("dark", "Dark"),
    ;

    companion object {
        fun fromId(id: String?): BoardTheme = entries.firstOrNull { it.id == id } ?: MATERIAL_YOU
    }
}
