package io.github.ah3ron.chessalarm.data

import io.github.ah3ron.chessalarm.R

/**
 * Visual theme of the chessboard; colors are resolved in the UI layer.
 * Themes with an [imageRes] render a full-board picture instead of plain
 * colored squares.
 */
enum class BoardTheme(
    val id: String,
    val label: String,
    val imageRes: Int? = null,
) {
    MATERIAL_YOU("material", "Material"),
    CLASSIC("classic", "Classic"),
    DARK("dark", "Dark"),
    BROWN("brown", "Brown", R.drawable.board_brown),
    GREEN("green", "Green", R.drawable.board_green),
    BLUE("blue", "Blue", R.drawable.board_blue),
    ;

    companion object {
        fun fromId(id: String?): BoardTheme = entries.firstOrNull { it.id == id } ?: MATERIAL_YOU
    }
}
