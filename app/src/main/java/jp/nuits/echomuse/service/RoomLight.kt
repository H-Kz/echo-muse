package jp.nuits.echomuse.service

/**
 * Decides when the room has become dark or bright. The gap between the two limits, and the time a
 * level has to last, keep the screen's own light and passing shadows from switching it back and forth.
 */
internal class RoomLight(var dark: Boolean = false) {
    /** How long this level must last before [dark] flips, or null when nothing should change. */
    fun delayFor(lux: Float): Long? = when {
        !dark && lux <= DARK_LUX -> DARK_AFTER_MS
        dark && lux >= BRIGHT_LUX -> BRIGHT_AFTER_MS
        else -> null
    }

    companion object {
        const val DARK_LUX = 10f
        const val BRIGHT_LUX = 30f
        const val DARK_AFTER_MS = 10_000L
        const val BRIGHT_AFTER_MS = 3_000L
    }
}
