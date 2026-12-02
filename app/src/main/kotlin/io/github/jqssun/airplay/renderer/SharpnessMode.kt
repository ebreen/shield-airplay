package io.github.jqssun.airplay.renderer

enum class SharpnessMode(val storageValue: String, val strength: Float) {
    OFF("off", 0f),
    LOW("low", 0.35f),
    HIGH("high", 0.70f);

    fun next(): SharpnessMode = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromStorage(raw: String?): SharpnessMode =
            entries.firstOrNull { it.storageValue == raw } ?: LOW
    }
}
