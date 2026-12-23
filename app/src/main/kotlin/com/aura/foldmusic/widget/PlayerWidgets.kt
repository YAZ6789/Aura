package com.aura.foldmusic.widget

import kotlinx.coroutines.flow.filter
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews
import com.aura.foldmusic.AuraApplication
import com.aura.foldmusic.MainActivity
import com.aura.foldmusic.R
import com.aura.foldmusic.TroubleLog
import com.aura.foldmusic.services.AuraUiState
import com.aura.foldmusic.ui.screens.decks.CassetteDesign
import com.aura.foldmusic.ui.screens.decks.IpodEra
import com.aura.foldmusic.ui.screens.decks.IpodSkin
import com.aura.foldmusic.ui.screens.decks.RecordStyle
import com.aura.foldmusic.ui.screens.decks.TurntableDesign
import kotlin.math.max
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** A small player for the home screen. The picture opens Aura; the three buttons control the music. */
sealed class PlayerWidget(internal val kind: WidgetKind) : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        val key = intent.action?.removePrefix(ACTION)?.let { name -> WidgetKey.entries.firstOrNull { it.name == name } }
        if (key == null) return super.onReceive(context, intent)
        val player = AuraApplication.instance.controller
        player.haptics.mechanicalClick(player.uiState.value.glowSettings.hapticControls)
        when (key) {
            WidgetKey.PREVIOUS -> player.previousTrack()
            WidgetKey.PLAY -> player.togglePlayPause()
            WidgetKey.NEXT -> player.nextTrack()
        }
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        WidgetSync.show(context, this, ids, WidgetSync.look(AuraApplication.instance.controller.uiState.value))
    }

    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, id: Int, options: Bundle) =
        onUpdate(context, manager, intArrayOf(id))

    internal companion object { const val ACTION = "com.aura.foldmusic.widget." }
}

class RecordWidget : PlayerWidget(WidgetKind.RECORD)
class NanoWidget : PlayerWidget(WidgetKind.NANO)
class TapeWidget : PlayerWidget(WidgetKind.TAPE)

internal object WidgetSync {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + TroubleLog.catcher)
    val all: List<PlayerWidget> = listOf(RecordWidget(), NanoWidget(), TapeWidget())

    /** Redraws the widgets whenever something they show has changed. */
    fun start(app: AuraApplication) {
        scope.launch {
            // Nothing is redrawn while the screen is off; turning it on passes on how things stand by then
            app.controller.uiState.filter { !it.isScreenOff }.map(::look).distinctUntilChanged().collectLatest { look ->
                delay(150) // a new song arrives in several small steps
                val manager = AppWidgetManager.getInstance(app) ?: return@collectLatest
                all.forEach { w -> show(app, w, runCatching { manager.getAppWidgetIds(ComponentName(app, w.javaClass)) }.getOrNull() ?: IntArray(0), look) }
            }
        }
    }

    fun look(s: AuraUiState): WidgetLook {
        val gs = s.glowSettings
        val skin = IpodSkin.byId(gs.widgetNanoId.ifEmpty { gs.ipodSkinId })
        return WidgetLook(
            title = s.currentTrack?.title.orEmpty(),
            artist = s.currentTrack?.artist.orEmpty(),
            art = s.currentArtwork,
            palette = s.albumPalette.map { it.composeColor },
            playing = s.isPlaying && s.hasActiveTrack,
            progress = (s.currentTime / max(1.0, s.duration) * 20).toInt().coerceIn(0, 20),
            turntable = TurntableDesign.byId(gs.widgetTurntableId.ifEmpty { gs.turntableDesignId }),
            record = RecordStyle.byId(gs.recordStyleId),
            nano = if (skin.era == IpodEra.NANO) skin else IpodSkin.byId("nano_blue"),
            tape = CassetteDesign.byId(gs.widgetTapeId.ifEmpty { gs.cassetteDesignId }),
            dark = gs.ipodDarkScreen
        )
    }

    fun show(context: Context, widget: PlayerWidget, ids: IntArray, look: WidgetLook) {
        if (ids.isEmpty()) return
        val manager = AppWidgetManager.getInstance(context) ?: return
        ids.forEach { id ->
            runCatching {
                val sizes = sizes(manager.getAppWidgetOptions(id), widget.kind)
                manager.updateAppWidget(id, if (sizes.size == 1) views(context, widget, look, sizes[0]) else RemoteViews(sizes.associateWith { views(context, widget, look, it) }))
            }
        }
    }

    /** The widget has one size per screen and direction the launcher uses. */
    internal fun sizes(options: Bundle, kind: WidgetKind): List<SizeF> {
        @Suppress("DEPRECATION")
        val given = (if (Build.VERSION.SDK_INT >= 33) options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        else options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES)).orEmpty()
        val list = given.filter { it.width >= 40 && it.height >= 40 }.distinct().take(4)
        if (list.isNotEmpty()) return list
        val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        if (w >= 40 && h >= 40) return listOf(SizeF(w.toFloat(), h.toFloat()))
        return listOf(if (kind == WidgetKind.NANO) SizeF(150f, 250f) else SizeF(250f, 158f))
    }

    internal fun views(context: Context, widget: PlayerWidget, look: WidgetLook, size: SizeF): RemoteViews {
        val scale = context.resources.displayMetrics.density.coerceAtMost(620f / max(size.width, size.height))
        val open = PendingIntent.getActivity(
            context, 40, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return RemoteViews(context.packageName, R.layout.widget_player).apply {
            setImageViewBitmap(R.id.widget_body, WidgetArt.draw(widget.kind, look, size.width, size.height, scale))
            setContentDescription(R.id.widget_body, if (look.hasSong) "${look.title}, ${look.artist}. Open Aura" else "Open Aura")
            setOnClickPendingIntent(R.id.widget_body, open)
            WidgetArt.keys(widget.kind, size.width, size.height).forEach { (key, at) ->
                val id = when (key) { WidgetKey.PREVIOUS -> R.id.widget_previous; WidgetKey.PLAY -> R.id.widget_play; WidgetKey.NEXT -> R.id.widget_next }
                val dp = TypedValue.COMPLEX_UNIT_DIP
                setViewLayoutWidth(id, at.width, dp)
                setViewLayoutHeight(id, at.height, dp)
                setViewLayoutMargin(id, RemoteViews.MARGIN_LEFT, at.left, dp)
                setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, at.top, dp)
                setContentDescription(id, when (key) { WidgetKey.PREVIOUS -> "Previous song"; WidgetKey.PLAY -> if (look.playing) "Pause" else "Play"; WidgetKey.NEXT -> "Next song" })
                setOnClickPendingIntent(
                    id, if (!look.hasSong) open else PendingIntent.getBroadcast(
                        context, 41, Intent(context, widget.javaClass).setAction(PlayerWidget.ACTION + key.name), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                    )
                )
            }
        }
    }

    /** Asks the home screen to add a widget. */
    fun offer(context: Context, widget: PlayerWidget): Boolean {
        val manager = AppWidgetManager.getInstance(context) ?: return false
        return runCatching { manager.isRequestPinAppWidgetSupported && manager.requestPinAppWidget(ComponentName(context, widget.javaClass), null, null) }.getOrDefault(false)
    }
}
