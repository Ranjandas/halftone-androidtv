package io.github.ranjandas.halftone.core

enum class TvInputType(val sortOrder: Int, val displayPrefix: String) {
    HDMI(0, "HDMI"),
    COMPONENT(1, "Component"),
    COMPOSITE(2, "AV"),
    DISPLAY_PORT(3, "DisplayPort"),
    DVI(4, "DVI"),
    VGA(5, "VGA"),
    OTHER(6, "Input"),
    TUNER(7, "TV"),
}

data class RawTvInput(
    val id: String,
    val type: TvInputType,
    val isPassthrough: Boolean,
    val label: String,
    val customLabel: String = "",
    val hdmiPortId: Int? = null,
    val isConnected: Boolean = true,
    val isHidden: Boolean = false,
)

data class TvInputItem(
    val id: String,
    val key: String,
    val label: String,
    val detail: String,
)

object TvInputLogic {

    fun buildInputList(raw: List<RawTvInput>): List<TvInputItem> {
        val passthrough = raw.filter { it.isPassthrough && !it.isHidden && it.type != TvInputType.TUNER }
        if (passthrough.isEmpty()) return emptyList()

        val sorted = passthrough.sortedWith(
            compareBy<RawTvInput> { it.type.sortOrder }
                .thenBy { if (it.hdmiPortId != null && it.hdmiPortId > 0) it.hdmiPortId else Int.MAX_VALUE }
                .thenBy { it.label.lowercase() }
                .thenBy { it.id },
        )

        val typeCounters = mutableMapOf<TvInputType, Int>()
        val provisional = sorted.map { input ->
            val seq = (typeCounters[input.type] ?: 0) + 1
            typeCounters[input.type] = seq
            val number = if (input.type == TvInputType.HDMI && input.hdmiPortId != null && input.hdmiPortId > 0) {
                input.hdmiPortId
            } else {
                seq
            }
            val cleanRawLabel = input.label.trim().take(24)
            val baseLabel = when (input.type) {
                TvInputType.OTHER -> cleanRawLabel.ifEmpty { "${input.type.displayPrefix} $number" }
                else -> "${input.type.displayPrefix} $number"
            }

            val cleanCustom = input.customLabel.trim().take(24)
            val detail = when {
                cleanCustom.isNotEmpty() && !cleanCustom.equals(baseLabel, ignoreCase = true) -> cleanCustom
                input.type != TvInputType.OTHER &&
                    cleanRawLabel.isNotEmpty() &&
                    !cleanRawLabel.equals(baseLabel, ignoreCase = true) -> cleanRawLabel
                !input.isConnected -> "No signal"
                else -> ""
            }

            RawMapped(
                input = input,
                baseKey = "${input.type.name}:$number",
                label = baseLabel,
                detail = detail,
            )
        }

        val keyCounts = provisional.groupingBy { it.baseKey }.eachCount()
        val seenKeys = mutableMapOf<String, Int>()
        return provisional.map { mapped ->
            val total = keyCounts[mapped.baseKey] ?: 1
            val finalKey = if (total == 1) {
                mapped.baseKey
            } else {
                val occ = (seenKeys[mapped.baseKey] ?: 0) + 1
                seenKeys[mapped.baseKey] = occ
                "${mapped.baseKey}:$occ"
            }
            TvInputItem(
                id = mapped.input.id,
                key = finalKey,
                label = mapped.label,
                detail = mapped.detail,
            )
        }
    }

    private data class RawMapped(
        val input: RawTvInput,
        val baseKey: String,
        val label: String,
        val detail: String,
    )
}
