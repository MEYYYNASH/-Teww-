package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.os.Build
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.playback.PlaybackService
import java.io.File

enum class TewwWidgetVariant(
    val id: String,
    val layoutRes: Int,
    val hasProgressBar: Boolean,
    val hasLyricsLine: Boolean,
    val artworkSizePx: Int
) {
    MINI_2X2("mini_2x2", R.layout.widget_teww_mini, hasProgressBar = true, hasLyricsLine = false, artworkSizePx = 128),
    COMPACT_4X1("compact_4x1", R.layout.widget_teww_compact, hasProgressBar = false, hasLyricsLine = false, artworkSizePx = 112),
    PLAYER_4X2("player_4x2", R.layout.widget_teww_player, hasProgressBar = true, hasLyricsLine = false, artworkSizePx = 160),
    LYRICS_4X2("lyrics_4x2", R.layout.widget_teww_lyrics, hasProgressBar = false, hasLyricsLine = true, artworkSizePx = 120),
    LARGE_4X4("large_4x4", R.layout.widget_teww_large, hasProgressBar = true, hasLyricsLine = true, artworkSizePx = 320)
}

/**
 * Native Android Home Screen Widget suite synced live with PlaybackService and TEWW theme state.
 * Supports 5 responsive layouts: 2x2 Mini, 4x1 Compact, 4x2 Music, 4x2 Synced Lyrics, and 4x4 Large.
 */
open class TewwPlayerWidgetProvider(
    private val variant: TewwWidgetVariant = TewwWidgetVariant.PLAYER_4X2
) : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, null).orEmpty()
        val artist = prefs.getString(KEY_ARTIST, null).orEmpty()
        val artworkPath = prefs.getString(KEY_ARTWORK, null)
        val isPlaying = prefs.getBoolean(KEY_IS_PLAYING, false)
        val progressPercent = prefs.getInt(KEY_PROGRESS, 0)
        val lyricLine = prefs.getString(KEY_LYRIC_LINE, null)
        val isDarkTheme = prefs.getBoolean(KEY_IS_DARK, true)

        for (widgetId in appWidgetIds) {
            val views = buildRemoteViews(
                context = context,
                variant = variant,
                title = title,
                artist = artist,
                artworkPath = artworkPath,
                isPlaying = isPlaying,
                progressPercent = progressPercent,
                lyricLine = lyricLine,
                isDarkTheme = isDarkTheme
            )
            appWidgetManager.updateAppWidget(widgetId, views)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == ACTION_PLAY_PAUSE || action == ACTION_NEXT || action == ACTION_PREV) {
            val serviceIntent = Intent(context, PlaybackService::class.java).apply {
                this.action = action
            }
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            }.onFailure {
                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                runCatching { context.startActivity(openIntent) }
            }
        }
    }

    companion object {
        private const val PREFS_NAME = "teww_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_ARTWORK = "artwork"
        private const val KEY_IS_PLAYING = "is_playing"
        private const val KEY_PROGRESS = "progress_pct"
        private const val KEY_LYRIC_LINE = "lyric_line"
        private const val KEY_IS_DARK = "is_dark_theme"
        private const val KEY_ACCENT_ARGB = "accent_argb"

        const val ACTION_PLAY_PAUSE = "com.example.widget.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "com.example.widget.ACTION_NEXT"
        const val ACTION_PREV = "com.example.widget.ACTION_PREV"

        private val allProviders: List<Pair<Class<out TewwPlayerWidgetProvider>, TewwWidgetVariant>> = listOf(
            TewwPlayerWidgetProvider::class.java to TewwWidgetVariant.PLAYER_4X2,
            TewwMiniWidgetProvider::class.java to TewwWidgetVariant.MINI_2X2,
            TewwCompactWidgetProvider::class.java to TewwWidgetVariant.COMPACT_4X1,
            TewwLyricsWidgetProvider::class.java to TewwWidgetVariant.LYRICS_4X2,
            TewwLargeWidgetProvider::class.java to TewwWidgetVariant.LARGE_4X4
        )

        fun updateWidgets(
            context: Context,
            title: String,
            artist: String,
            artworkPath: String?,
            isPlaying: Boolean,
            progressPercent: Int = 0,
            lyricLine: String? = null,
            isDarkTheme: Boolean? = null,
            accentArgb: Int? = null
        ) {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val prevTitle = prefs.getString(KEY_TITLE, null)
            val effectiveDark = isDarkTheme ?: prefs.getBoolean(KEY_IS_DARK, true)
            val effectiveLyric = when {
                lyricLine != null -> lyricLine
                title != prevTitle -> null
                else -> prefs.getString(KEY_LYRIC_LINE, null)
            }
            val clampedProgress = progressPercent.coerceIn(0, 100)

            prefs.edit().apply {
                putString(KEY_TITLE, title)
                putString(KEY_ARTIST, artist)
                putString(KEY_ARTWORK, artworkPath)
                putBoolean(KEY_IS_PLAYING, isPlaying)
                putInt(KEY_PROGRESS, clampedProgress)
                if (lyricLine != null || title != prevTitle) {
                    putString(KEY_LYRIC_LINE, effectiveLyric)
                }
                if (isDarkTheme != null) putBoolean(KEY_IS_DARK, isDarkTheme)
                if (accentArgb != null) putInt(KEY_ACCENT_ARGB, accentArgb)
            }.apply()

            val manager = AppWidgetManager.getInstance(appCtx) ?: return
            for ((cls, variant) in allProviders) {
                val component = ComponentName(appCtx, cls)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isEmpty()) continue
                val views = buildRemoteViews(
                    context = appCtx,
                    variant = variant,
                    title = title,
                    artist = artist,
                    artworkPath = artworkPath,
                    isPlaying = isPlaying,
                    progressPercent = clampedProgress,
                    lyricLine = effectiveLyric,
                    isDarkTheme = effectiveDark
                )
                for (id in ids) {
                    manager.updateAppWidget(id, views)
                }
            }
        }

        fun requestPinWidget(context: Context, variantId: String): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
            val appWidgetManager = context.getSystemService(AppWidgetManager::class.java) ?: return false
            if (!appWidgetManager.isRequestPinAppWidgetSupported) return false
            val cls = when (variantId) {
                TewwWidgetVariant.MINI_2X2.id -> TewwMiniWidgetProvider::class.java
                TewwWidgetVariant.COMPACT_4X1.id -> TewwCompactWidgetProvider::class.java
                TewwWidgetVariant.LYRICS_4X2.id -> TewwLyricsWidgetProvider::class.java
                TewwWidgetVariant.LARGE_4X4.id -> TewwLargeWidgetProvider::class.java
                else -> TewwPlayerWidgetProvider::class.java
            }
            val provider = ComponentName(context, cls)
            return appWidgetManager.requestPinAppWidget(provider, null, null)
        }

        private fun buildRemoteViews(
            context: Context,
            variant: TewwWidgetVariant,
            title: String,
            artist: String,
            artworkPath: String?,
            isPlaying: Boolean,
            progressPercent: Int,
            lyricLine: String?,
            isDarkTheme: Boolean
        ): RemoteViews {
            val views = RemoteViews(context.packageName, variant.layoutRes)
            views.setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (isDarkTheme) R.drawable.widget_glass_bg else R.drawable.widget_glass_bg_light
            )

            val primaryTextColor = if (isDarkTheme) 0xFFF6F7FF.toInt() else 0xFF121526.toInt()
            val secondaryTextColor = if (isDarkTheme) 0xFFA6ACC8.toInt() else 0xFF525874.toInt()
            views.setTextColor(R.id.widget_title, primaryTextColor)
            views.setTextColor(R.id.widget_artist, secondaryTextColor)
            views.setInt(R.id.widget_btn_prev, "setColorFilter", primaryTextColor)
            views.setInt(R.id.widget_btn_next, "setColorFilter", primaryTextColor)

            views.setTextViewText(
                R.id.widget_title,
                title.ifBlank { context.getString(R.string.app_name) }
            )
            views.setTextViewText(
                R.id.widget_artist,
                artist.ifBlank { context.getString(R.string.widget_idle_subtitle) }
            )
            views.setImageViewResource(
                R.id.widget_btn_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )

            if (variant.hasProgressBar) {
                views.setProgressBar(R.id.widget_progress, 100, progressPercent.coerceIn(0, 100), false)
            }
            if (variant.hasLyricsLine) {
                val lineText = lyricLine?.takeIf { it.isNotBlank() }
                    ?: context.getString(R.string.widget_lyrics_placeholder)
                views.setTextViewText(R.id.widget_lyric_line, lineText)
                views.setTextColor(R.id.widget_lyric_line, primaryTextColor)
            }

            val bitmap = decodeRoundedArtwork(artworkPath, variant.artworkSizePx)
            if (bitmap != null) {
                views.setImageViewBitmap(R.id.widget_artwork, bitmap)
            } else {
                views.setImageViewResource(R.id.widget_artwork, R.drawable.ic_widget_note)
            }

            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                100,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPending)
            views.setOnClickPendingIntent(R.id.widget_artwork, openAppPending)
            views.setOnClickPendingIntent(R.id.widget_meta_container, openAppPending)

            views.setOnClickPendingIntent(
                R.id.widget_btn_prev,
                controlPendingIntent(context, ACTION_PREV, 101)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_play_pause,
                controlPendingIntent(context, ACTION_PLAY_PAUSE, 102)
            )
            views.setOnClickPendingIntent(
                R.id.widget_btn_next,
                controlPendingIntent(context, ACTION_NEXT, 103)
            )
            return views
        }

        private fun controlPendingIntent(
            context: Context,
            action: String,
            requestCode: Int
        ): PendingIntent {
            val intent = Intent(context, TewwPlayerWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun decodeRoundedArtwork(path: String?, targetPx: Int): Bitmap? {
            if (path.isNullOrBlank() || path.startsWith("http://") || path.startsWith("https://")) {
                return null
            }
            val file = File(path)
            if (!file.exists()) return null
            return runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, bounds)
                var sample = 1
                while (bounds.outWidth / sample > targetPx * 2 && bounds.outHeight / sample > targetPx * 2) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                val raw = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null
                val trimmed = com.example.data.ArtworkFramingEngine.trimLetterboxAndPillarbox(raw)
                if (trimmed !== raw) raw.recycle()

                val output = Bitmap.createBitmap(targetPx, targetPx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(output)
                val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                val rect = RectF(0f, 0f, targetPx.toFloat(), targetPx.toFloat())
                val radius = (targetPx * 0.18f)
                canvas.drawRoundRect(rect, radius, radius, paint)
                paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)

                // Center-fill preserving aspect ratio (zero squashing)
                val scale = maxOf(
                    targetPx.toFloat() / trimmed.width.coerceAtLeast(1),
                    targetPx.toFloat() / trimmed.height.coerceAtLeast(1)
                )
                val dstW = trimmed.width * scale
                val dstH = trimmed.height * scale
                val dstLeft = (targetPx - dstW) / 2f
                val dstTop = (targetPx - dstH) / 2f
                canvas.drawBitmap(trimmed, null, RectF(dstLeft, dstTop, dstLeft + dstW, dstTop + dstH), paint)
                trimmed.recycle()
                output
            }.getOrNull()
        }
    }
}

class TewwMiniWidgetProvider : TewwPlayerWidgetProvider(TewwWidgetVariant.MINI_2X2)

class TewwCompactWidgetProvider : TewwPlayerWidgetProvider(TewwWidgetVariant.COMPACT_4X1)

class TewwLyricsWidgetProvider : TewwPlayerWidgetProvider(TewwWidgetVariant.LYRICS_4X2)

class TewwLargeWidgetProvider : TewwPlayerWidgetProvider(TewwWidgetVariant.LARGE_4X4)
