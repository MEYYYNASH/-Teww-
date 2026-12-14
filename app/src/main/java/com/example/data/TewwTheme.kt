package com.example.data

enum class TewwTheme(
    val id: String,
    val displayName: String,
    val swatchPrimaryHex: Long,
    val swatchAccentHex: Long,
    val isLightSurface: Boolean
) {
    VINYL(
        id = "vinyl",
        displayName = "Vinyl",
        swatchPrimaryHex = 0xFFEFE6D2,
        swatchAccentHex = 0xFF3D63D6,
        isLightSurface = true
    ),
    MIDNIGHT(
        id = "midnight",
        displayName = "Midnight",
        swatchPrimaryHex = 0xFF0E1220,
        swatchAccentHex = 0xFF7F9BF0,
        isLightSurface = false
    ),
    SUNSET(
        id = "sunset",
        displayName = "Sunset",
        swatchPrimaryHex = 0xFF230F1E,
        swatchAccentHex = 0xFFFF8A5C,
        isLightSurface = false
    ),
    FOREST(
        id = "forest",
        displayName = "Forest",
        swatchPrimaryHex = 0xFF0B1814,
        swatchAccentHex = 0xFF5FE0A8,
        isLightSurface = false
    ),
    ORCHID(
        id = "orchid",
        displayName = "Orchid",
        swatchPrimaryHex = 0xFF150D26,
        swatchAccentHex = 0xFFD98CFF,
        isLightSurface = false
    );

    companion object {
        fun fromId(id: String?): TewwTheme =
            entries.firstOrNull { it.id == id } ?: VINYL
    }
}
