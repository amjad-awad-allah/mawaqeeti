package com.amjad.mawaqeeti.data.model

/** What plays when a prayer starts. Chosen per prayer. The adhan screen opens in every case. */
enum class AdhanSound {
    /** The muezzin that comes with the app. */
    FULL,

    /** A recording the user picked from the device or a USB stick. */
    CUSTOM,
    SHORT,
    SILENT;

    companion object {
        fun of(name: String?): AdhanSound = entries.firstOrNull { it.name == name } ?: FULL
    }
}
