package io.github.ranjandas.halftone.data

import android.content.Context
import android.content.Intent
import android.media.tv.TvContract
import android.media.tv.TvInputInfo
import android.media.tv.TvInputManager
import android.os.Handler
import android.os.Looper
import io.github.ranjandas.halftone.core.RawTvInput
import io.github.ranjandas.halftone.core.TvInputItem
import io.github.ranjandas.halftone.core.TvInputLogic
import io.github.ranjandas.halftone.core.TvInputType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class TvInputRepository internal constructor(
    private val context: Context?,
    private val rawProvider: (() -> List<RawTvInput>)? = null,
    private val launchHandler: ((TvInputItem) -> Boolean)? = null,
) {
    constructor(context: Context) : this(context.applicationContext, null, null)

    private val tvInputManager: TvInputManager? = runCatching {
        context?.getSystemService(Context.TV_INPUT_SERVICE) as? TvInputManager
    }.getOrNull()

    private val _inputs = MutableStateFlow(queryInputs())
    val inputs: StateFlow<List<TvInputItem>> = _inputs.asStateFlow()

    private var callbackRegistered = false
    private val tvCallback by lazy {
        object : TvInputManager.TvInputCallback() {
            override fun onInputAdded(inputId: String?) = refresh()
            override fun onInputRemoved(inputId: String?) = refresh()
            override fun onInputUpdated(inputId: String?) = refresh()
            override fun onInputStateChanged(inputId: String?, state: Int) = refresh()
        }
    }

    fun startWatching() {
        val mgr = tvInputManager ?: return
        if (callbackRegistered) return
        val ok = runCatching {
            mgr.registerCallback(tvCallback, Handler(Looper.getMainLooper()))
            true
        }.getOrDefault(false)
        callbackRegistered = ok
        refresh()
    }

    fun stopWatching() {
        val mgr = tvInputManager ?: return
        if (!callbackRegistered) return
        runCatching { mgr.unregisterCallback(tvCallback) }
        callbackRegistered = false
    }

    fun refresh() {
        _inputs.value = queryInputs()
    }

    fun switchToInput(item: TvInputItem): Boolean {
        launchHandler?.let { return it(item) }
        val ctx = context ?: return false
        return runCatching {
            val uri = TvContract.buildChannelUriForPassthroughInput(item.id)
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (intent.resolveActivity(ctx.packageManager) == null) return false
            ctx.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun queryInputs(): List<TvInputItem> {
        val rawList = if (rawProvider != null) {
            rawProvider.invoke()
        } else {
            val ctx = context ?: return emptyList()
            val mgr = tvInputManager ?: return emptyList()
            val infos = runCatching { mgr.tvInputList }.getOrDefault(emptyList())
            infos.mapNotNull { info -> mapInfo(ctx, mgr, info) }
        }
        return TvInputLogic.buildInputList(rawList)
    }

    private fun mapInfo(ctx: Context, mgr: TvInputManager, info: TvInputInfo): RawTvInput? = runCatching {
        val isPassthrough = info.isPassthroughInput
        val mappedType = mapType(info.type)
        val label = info.loadLabel(ctx)?.toString()?.trim().orEmpty()
        val customLabel = runCatching { info.loadCustomLabel(ctx)?.toString()?.trim().orEmpty() }.getOrDefault("")
        val portId = extractHdmiPortId(mappedType, label, info.id)
        val isConnected = runCatching {
            mgr.getInputState(info.id) != TvInputManager.INPUT_STATE_DISCONNECTED
        }.getOrDefault(true)
        val isHidden = runCatching { info.isHidden(ctx) }.getOrDefault(false)

        RawTvInput(
            id = info.id,
            type = mappedType,
            isPassthrough = isPassthrough,
            label = label,
            customLabel = customLabel,
            hdmiPortId = portId,
            isConnected = isConnected,
            isHidden = isHidden,
        )
    }.getOrNull()

    private fun extractHdmiPortId(type: TvInputType, label: String, id: String): Int? {
        if (type != TvInputType.HDMI) return null
        return HDMI_PORT_REGEX.find("$label $id")?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun mapType(type: Int): TvInputType = when (type) {
        TvInputInfo.TYPE_TUNER -> TvInputType.TUNER
        TvInputInfo.TYPE_HDMI -> TvInputType.HDMI
        TvInputInfo.TYPE_COMPONENT -> TvInputType.COMPONENT
        TvInputInfo.TYPE_COMPOSITE -> TvInputType.COMPOSITE
        TvInputInfo.TYPE_DISPLAY_PORT -> TvInputType.DISPLAY_PORT
        TvInputInfo.TYPE_DVI -> TvInputType.DVI
        TvInputInfo.TYPE_VGA -> TvInputType.VGA
        else -> TvInputType.OTHER
    }

    companion object {
        private val HDMI_PORT_REGEX = Regex("""hdmi[^0-9]*([1-9]\d*)""", RegexOption.IGNORE_CASE)
    }
}
