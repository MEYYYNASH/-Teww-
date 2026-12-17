package com.example.ui.components

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.LyricsParser
import com.example.data.local.SongEntity
import com.example.network.KhmerLyricsTranslation
import com.example.ui.theme.KhmerFontOption
import com.example.ui.theme.LocalTewwColors
import com.example.ui.theme.containsKhmerScript
import com.example.ui.theme.khmerSafeTextStyle
import com.example.ui.theme.titleStyleForText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.coroutineContext
import kotlin.math.PI
import kotlin.math.cos

enum class LyricPosterTheme(
    val id: String,
    val displayName: String
) {
    FROSTED_GLASS("frosted", "Frosted Glass"),
    POP_STICKER("pop", "Pop Sticker"),
    VINYL_GOLD("vinyl", "Vinyl Gold"),
    SWISS_MONO("mono", "Swiss Mono")
}

enum class PosterAspectMode(
    val id: String,
    val label: String,
    val widthPx: Int,
    val heightPx: Int,
    val ratioFloat: Float
) {
    PORTRAIT_4_5("4_5", "4:5 Post", 1080, 1350, 4f / 5f),
    STORY_9_16("9_16", "9:16 Story", 1080, 1920, 9f / 16f)
}

enum class ExportStudioMode(val id: String, val label: String) {
    PNG_POSTER("png", "PNG Poster"),
    MP4_VIDEO("mp4", "1080p MP4 Video")
}

object LyricCardBitmapRenderer {

    fun renderPosterBitmap(
        context: Context,
        song: SongEntity,
        selectedLines: List<Pair<String, String?>>,
        includeKhmer: Boolean,
        includeWatermark: Boolean,
        theme: LyricPosterTheme,
        khmerFontOption: KhmerFontOption,
        primaryGlowArgb: Int,
        secondaryGlowArgb: Int,
        aspectMode: PosterAspectMode = PosterAspectMode.PORTRAIT_4_5
    ): Bitmap {
        val width = aspectMode.widthPx
        val height = aspectMode.heightPx
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        when (theme) {
            LyricPosterTheme.FROSTED_GLASS -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, width.toFloat(), height.toFloat(),
                    intArrayOf(0xFF0E1424.toInt(), 0xFF141B30.toInt(), 0xFF090D18.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        width * 0.22f, height * 0.18f, width * 0.72f,
                        intArrayOf((primaryGlowArgb and 0x00FFFFFF) or 0x66000000, 0x00000000),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(width * 0.22f, height * 0.18f, width * 0.72f, orbPaint)

                val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        width * 0.85f, height * 0.80f, width * 0.65f,
                        intArrayOf((secondaryGlowArgb and 0x00FFFFFF) or 0x55000000, 0x00000000),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(width * 0.85f, height * 0.80f, width * 0.65f, orb2Paint)

                val glassCard = RectF(64f, 64f, width - 64f, height - 64f)
                val glassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x36FFFFFF }
                canvas.drawRoundRect(glassCard, 56f, 56f, glassFill)
                strokePaint.color = 0x55FFFFFF
                strokePaint.strokeWidth = 3f
                canvas.drawRoundRect(glassCard, 56f, 56f, strokePaint)
            }

            LyricPosterTheme.POP_STICKER -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(0xFFFBF6EA.toInt(), 0xFFEDE4FF.toInt(), 0xFFDDD3FF.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                val shadowRect = RectF(82f, 84f, width - 54f, height - 54f)
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF14121F.toInt() }
                canvas.drawRoundRect(shadowRect, 48f, 48f, shadowPaint)

                val cardRect = RectF(64f, 64f, width - 74f, height - 74f)
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFBF6EA.toInt() }
                canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)
                strokePaint.color = 0xFF14121F.toInt()
                strokePaint.strokeWidth = 7f
                canvas.drawRoundRect(cardRect, 48f, 48f, strokePaint)
            }

            LyricPosterTheme.VINYL_GOLD -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(0xFF1C160E.toInt(), 0xFF110C07.toInt(), 0xFF070503.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        width * 0.5f, height * 0.24f, width * 0.66f,
                        intArrayOf(0x4DE5C06E, 0x00000000),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(width * 0.5f, height * 0.24f, width * 0.66f, glow)

                val frame = RectF(64f, 64f, width - 64f, height - 64f)
                strokePaint.color = 0x88E5C06E.toInt()
                strokePaint.strokeWidth = 3f
                canvas.drawRoundRect(frame, 44f, 44f, strokePaint)
            }

            LyricPosterTheme.SWISS_MONO -> {
                bgPaint.color = 0xFFF7F7F4.toInt()
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
                val frame = RectF(64f, 64f, width - 64f, height - 64f)
                strokePaint.color = 0xFF0B0B0C.toInt()
                strokePaint.strokeWidth = 4f
                canvas.drawRect(frame, strokePaint)
            }
        }

        val primaryTextColor = when (theme) {
            LyricPosterTheme.FROSTED_GLASS -> 0xFFFFFFFF.toInt()
            LyricPosterTheme.POP_STICKER -> 0xFF14121F.toInt()
            LyricPosterTheme.VINYL_GOLD -> 0xFFFFF4DC.toInt()
            LyricPosterTheme.SWISS_MONO -> 0xFF0B0B0C.toInt()
        }
        val mutedTextColor = when (theme) {
            LyricPosterTheme.FROSTED_GLASS -> 0xFFD2DAEC.toInt()
            LyricPosterTheme.POP_STICKER -> 0xFF47415C.toInt()
            LyricPosterTheme.VINYL_GOLD -> 0xFFCDB994.toInt()
            LyricPosterTheme.SWISS_MONO -> 0xFF56565C.toInt()
        }
        val accentTextColor = when (theme) {
            LyricPosterTheme.FROSTED_GLASS -> (primaryGlowArgb or 0xFF000000.toInt())
            LyricPosterTheme.POP_STICKER -> 0xFF14121F.toInt()
            LyricPosterTheme.VINYL_GOLD -> 0xFFE5C06E.toInt()
            LyricPosterTheme.SWISS_MONO -> 0xFF0B0B0C.toInt()
        }

        val frauncesTypeface = loadFontSafe(context, R.font.fraunces, Typeface.SERIF)
        val interTypeface = loadFontSafe(context, R.font.inter, Typeface.SANS_SERIF)
        val dangrekTypeface = loadFontSafe(context, R.font.dangrek, Typeface.SANS_SERIF)
        val khmerTypeface = when (khmerFontOption) {
            KhmerFontOption.KANTUMRUY_PRO -> loadFontSafe(context, R.font.kantumruy_pro, Typeface.SANS_SERIF)
            KhmerFontOption.NOTO_SANS_KHMER -> loadFontSafe(context, R.font.noto_sans_khmer, Typeface.SANS_SERIF)
            KhmerFontOption.KOULEN -> loadFontSafe(context, R.font.koulen, Typeface.SANS_SERIF)
            KhmerFontOption.DANGREK -> dangrekTypeface
        }

        // Top artwork + song info
        val artLeft = 112f
        val artTop = 116f
        val artSize = 192f
        val artRect = RectF(artLeft, artTop, artLeft + artSize, artTop + artSize)
        val artBitmap = loadArtworkBitmap(song.artworkPath, 384)
        val artCorner = if (theme == LyricPosterTheme.SWISS_MONO) 6f else 34f
        if (artBitmap != null) {
            val saveCount = canvas.save()
            val path = android.graphics.Path().apply {
                addRoundRect(artRect, artCorner, artCorner, android.graphics.Path.Direction.CW)
            }
            canvas.clipPath(path)
            canvas.drawBitmap(artBitmap, null, artRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(saveCount)
            artBitmap.recycle()
        } else {
            val hueInt = android.graphics.Color.HSVToColor(floatArrayOf(song.hue % 360f, 0.72f, 0.56f))
            val fallbackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = hueInt }
            canvas.drawRoundRect(artRect, artCorner, artCorner, fallbackPaint)
        }
        if (theme == LyricPosterTheme.POP_STICKER || theme == LyricPosterTheme.SWISS_MONO) {
            val artBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 4f
                color = 0xFF14121F.toInt()
            }
            canvas.drawRoundRect(artRect, artCorner, artCorner, artBorder)
        }

        val textLeft = (artLeft + artSize + 36).toInt()
        val headerWidth = (width - 112 - textLeft).coerceAtLeast(300)
        val titleTypeface = if (containsKhmerScript(song.title)) dangrekTypeface else frauncesTypeface
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = primaryTextColor
            textSize = 48f
            typeface = Typeface.create(titleTypeface, Typeface.BOLD)
        }
        val titleLayout = StaticLayout.Builder.obtain(song.title, 0, song.title.length, titlePaint, headerWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(2)
            .setLineSpacing(6f, 1.15f)
            .build()
        canvas.save()
        canvas.translate(textLeft.toFloat(), artTop + 18f)
        titleLayout.draw(canvas)
        canvas.restore()

        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedTextColor
            textSize = 31f
            typeface = Typeface.create(interTypeface, Typeface.NORMAL)
        }
        val artistLayout = StaticLayout.Builder.obtain(song.artist, 0, song.artist.length, artistPaint, headerWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setMaxLines(1)
            .build()
        canvas.save()
        canvas.translate(textLeft.toFloat(), artTop + 26f + titleLayout.height + 12f)
        artistLayout.draw(canvas)
        canvas.restore()

        // Divider under header
        val divY = artTop + artSize + 44f
        val divPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (theme == LyricPosterTheme.POP_STICKER) 0xFF14121F.toInt() else (mutedTextColor and 0x00FFFFFF) or 0x44000000
            strokeWidth = if (theme == LyricPosterTheme.POP_STICKER) 4f else 2f
        }
        canvas.drawLine(112f, divY, width - 112f, divY, divPaint)

        // Lyric Lines Area
        val contentWidth = width - 224
        val startY = divY + if (aspectMode == PosterAspectMode.STORY_9_16) 110f else 56f
        val bottomLimit = height - 170f
        var cursorY = startY

        val count = selectedLines.size.coerceIn(1, 4)
        val primaryFontSize = when (count) {
            1 -> 58f
            2 -> 50f
            3 -> 43f
            else -> 38f
        }

        for ((index, pair) in selectedLines.take(4).withIndex()) {
            val (orig, khmer) = pair
            if (cursorY > bottomLimit) break

            val origIsKhmer = containsKhmerScript(orig)
            val lyricPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = primaryTextColor
                textSize = primaryFontSize
                typeface = if (origIsKhmer) {
                    Typeface.create(khmerTypeface, Typeface.BOLD)
                } else {
                    Typeface.create(frauncesTypeface, Typeface.BOLD)
                }
            }

            val lineSpacingMult = if (origIsKhmer) 1.48f else 1.24f
            val origLayout = StaticLayout.Builder.obtain(orig, 0, orig.length, lyricPaint, contentWidth - if (theme == LyricPosterTheme.POP_STICKER && index == 0) 36 else 0)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setMaxLines(3)
                .setLineSpacing(4f, lineSpacingMult)
                .build()

            if (theme == LyricPosterTheme.POP_STICKER && index == 0) {
                val pillH = origLayout.height + 34f
                val stickerRect = RectF(104f, cursorY - 12f, width - 104f, cursorY + pillH)
                val stickerFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFD8FF48.toInt() }
                canvas.drawRoundRect(stickerRect, 24f, 24f, stickerFill)
                val stickerStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 5f
                    color = 0xFF14121F.toInt()
                }
                canvas.drawRoundRect(stickerRect, 24f, 24f, stickerStroke)
                canvas.save()
                canvas.translate(126f, cursorY + 4f)
                origLayout.draw(canvas)
                canvas.restore()
                cursorY += pillH + 14f
            } else {
                canvas.save()
                canvas.translate(112f, cursorY)
                origLayout.draw(canvas)
                canvas.restore()
                cursorY += origLayout.height + 12f
            }

            if (includeKhmer && !khmer.isNullOrBlank() && cursorY < bottomLimit - 40f) {
                val khPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = accentTextColor
                    textSize = (primaryFontSize * 0.68f).coerceAtLeast(26f)
                    typeface = Typeface.create(khmerTypeface, Typeface.NORMAL)
                }
                val khLayout = StaticLayout.Builder.obtain(khmer, 0, khmer.length, khPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setMaxLines(2)
                    .setLineSpacing(6f, 1.50f)
                    .build()
                canvas.save()
                canvas.translate(112f, cursorY)
                khLayout.draw(canvas)
                canvas.restore()
                cursorY += khLayout.height + 16f
            }

            cursorY += when (count) {
                1 -> 28f
                2 -> 24f
                else -> 18f
            }
        }

        // Footer watermark
        if (includeWatermark) {
            val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when (theme) {
                    LyricPosterTheme.POP_STICKER -> 0xFF14121F.toInt()
                    LyricPosterTheme.VINYL_GOLD -> 0x33E5C06E
                    LyricPosterTheme.SWISS_MONO -> 0xFF0B0B0C.toInt()
                    LyricPosterTheme.FROSTED_GLASS -> 0x26FFFFFF
                }
            }
            val badgeRect = RectF(112f, height - 156f, 390f, height - 96f)
            canvas.drawRoundRect(badgeRect, 30f, 30f, badgePaint)

            val footerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when (theme) {
                    LyricPosterTheme.POP_STICKER -> 0xFFD8FF48.toInt()
                    LyricPosterTheme.SWISS_MONO -> 0xFFFFFFFF.toInt()
                    LyricPosterTheme.VINYL_GOLD -> 0xFFE5C06E.toInt()
                    LyricPosterTheme.FROSTED_GLASS -> 0xFFFFFFFF.toInt()
                }
                textSize = 24f
                typeface = Typeface.create(interTypeface, Typeface.BOLD)
                letterSpacing = 0.08f
            }
            canvas.drawText("TEWW MUSIC", 148f, height - 117f, footerTextPaint)

            val formatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedTextColor
                textSize = 24f
                typeface = Typeface.create(interTypeface, Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            val tag = song.formatLabel.ifBlank { "HI-FI LYRIC CARD" }
            canvas.drawText(tag, width - 112f, height - 117f, formatPaint)
        }

        return bmp
    }

    suspend fun exportToShareUri(context: Context, bitmap: Bitmap, titleSlug: String): Uri? =
        withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "lyric_cards").apply { mkdirs() }
                val cleanSlug = titleSlug.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "lyric" }
                val outFile = File(dir, "teww_${cleanSlug}_${System.currentTimeMillis()}.png")
                FileOutputStream(outFile).use { fos ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            }.getOrNull()
        }

    suspend fun saveToPicturesGallery(context: Context, bitmap: Bitmap, titleSlug: String): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
            runCatching {
                val cleanSlug = titleSlug.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(28).ifBlank { "lyric" }
                val fileName = "TEWW_Lyric_${cleanSlug}_${System.currentTimeMillis()}.png"
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/TEWW Music")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { os ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, os)
                }
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)
        }

        private fun loadFontSafe(context: Context, resId: Int, fallback: Typeface): Typeface =
        runCatching { ResourcesCompat.getFont(context, resId) ?: fallback }.getOrDefault(fallback)

    internal fun loadArtworkBitmap(path: String?, targetPx: Int): Bitmap? {
        if (path.isNullOrBlank() || path.startsWith("http", ignoreCase = true)) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sample = (maxOf(bounds.outWidth, bounds.outHeight) / targetPx).coerceAtLeast(1)
            val raw = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return@runCatching null
            val trimmed = com.example.data.ArtworkFramingEngine.trimLetterboxAndPillarbox(raw)
            if (trimmed !== raw) raw.recycle()
            trimmed
        }.getOrNull()
    }
}

private data class EncodedAacChunk(
    val data: ByteArray,
    val ptsUs: Long,
    val flags: Int
)

/**
 * On-Device 1080p MP4 Lyric Video Renderer using Hardware/Platform MediaCodec + MediaMuxer:
 * - Renders 30fps spinning vinyl artwork, active karaoke lyric highlight, optional Khmer lines, and progress bar
 * - Extracts local track audio clip (10s/20s/30s) with 1.2s fade-in and 1.5s fade-out into AAC audio track
 * - Reports live percentage & ETA countdown and cleans up cleanly on cancellation
 */
object TewwMp4LyricVideoRenderer {

    private const val FPS = 30

    suspend fun renderMp4Clip(
        context: Context,
        song: SongEntity,
        selectedLines: List<Pair<String, String?>>,
        includeKhmer: Boolean,
        includeWatermark: Boolean,
        theme: LyricPosterTheme,
        khmerFontOption: KhmerFontOption,
        primaryGlowArgb: Int,
        secondaryGlowArgb: Int,
        aspectMode: PosterAspectMode,
        durationSeconds: Int,
        clipStartMs: Long,
        onProgress: (progress: Float, etaSeconds: Int) -> Unit
    ): File? = withContext(Dispatchers.Default) {
        val dir = File(context.cacheDir, "lyric_videos").apply { mkdirs() }
        val cleanSlug = song.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "lyric" }
        val outFile = File(dir, "teww_${cleanSlug}_${System.currentTimeMillis()}.mp4")

        val safeDurationSec = durationSeconds.coerceIn(10, 30)
        val totalFrames = safeDurationSec * FPS
        val startWallMs = System.currentTimeMillis()
        onProgress(0.02f, safeDurationSec)

        // 1. Pre-encode faded local audio clip if available
        val audioPair = runCatching {
            extractAndFadeLocalAudioToAac(
                filePath = song.filePath,
                startMs = clipStartMs.coerceAtLeast(0L),
                durationMs = safeDurationSec * 1000L
            )
        }.getOrNull()
        coroutineContext.ensureActive()
        onProgress(0.12f, safeDurationSec)

        // 2. Render static base backdrop + header once onto offscreen bitmap
        val width = aspectMode.widthPx
        val height = aspectMode.heightPx
        val staticBg = LyricCardBitmapRenderer.renderPosterBitmap(
            context = context,
            song = song,
            selectedLines = emptyList(),
            includeKhmer = false,
            includeWatermark = includeWatermark,
            theme = theme,
            khmerFontOption = khmerFontOption,
            primaryGlowArgb = primaryGlowArgb,
            secondaryGlowArgb = secondaryGlowArgb,
            aspectMode = aspectMode
        )

        val artBitmap = LyricCardBitmapRenderer.loadArtworkBitmap(song.artworkPath, 520)
        val frauncesTypeface = runCatching { ResourcesCompat.getFont(context, R.font.fraunces) }.getOrNull() ?: Typeface.SERIF
        val khmerTypeface = when (khmerFontOption) {
            KhmerFontOption.KANTUMRUY_PRO -> runCatching { ResourcesCompat.getFont(context, R.font.kantumruy_pro) }.getOrNull()
            KhmerFontOption.NOTO_SANS_KHMER -> runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_khmer) }.getOrNull()
            KhmerFontOption.KOULEN -> runCatching { ResourcesCompat.getFont(context, R.font.koulen) }.getOrNull()
            KhmerFontOption.DANGREK -> runCatching { ResourcesCompat.getFont(context, R.font.dangrek) }.getOrNull()
        } ?: Typeface.SANS_SERIF

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var inputSurface: android.view.Surface? = null

        try {
            val videoFormat = MediaFormat.createVideoFormat("video/avc", width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                setInteger(MediaFormat.KEY_BIT_RATE, if (height > 1500) 6_000_000 else 4_800_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, FPS)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }
            encoder = MediaCodec.createEncoderByType("video/avc")
            encoder.configure(videoFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            inputSurface = encoder.createInputSurface()
            encoder.start()

            muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            var muxerStarted = false

            val bufferInfo = MediaCodec.BufferInfo()
            val lines = selectedLines.ifEmpty { listOf("\"${song.title}\" — ${song.artist}" to null) }.take(4)

            val activeColor = when (theme) {
                LyricPosterTheme.FROSTED_GLASS -> 0xFFFFFFFF.toInt()
                LyricPosterTheme.POP_STICKER -> 0xFF14121F.toInt()
                LyricPosterTheme.VINYL_GOLD -> 0xFFFFF4DC.toInt()
                LyricPosterTheme.SWISS_MONO -> 0xFF0B0B0C.toInt()
            }
            val dimColor = (activeColor and 0x00FFFFFF) or 0x66000000
            val khmerColor = when (theme) {
                LyricPosterTheme.FROSTED_GLASS -> (primaryGlowArgb or 0xFF000000.toInt())
                LyricPosterTheme.VINYL_GOLD -> 0xFFE5C06E.toInt()
                else -> 0xFF56565C.toInt()
            }
            val barBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x33FFFFFF }
            val barFgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = when (theme) {
                    LyricPosterTheme.POP_STICKER -> 0xFF14121F.toInt()
                    LyricPosterTheme.VINYL_GOLD -> 0xFFE5C06E.toInt()
                    else -> primaryGlowArgb or 0xFF000000.toInt()
                }
            }
            val vinylPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val groovePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
                color = 0x44FFFFFF
            }

            fun drainEncoder(endOfStream: Boolean) {
                if (endOfStream) encoder.signalEndOfInputStream()
                val timeoutUs = if (endOfStream) 10_000L else 0L
                loop@ while (true) {
                    val outIdx = encoder.dequeueOutputBuffer(bufferInfo, timeoutUs)
                    when {
                        outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                            if (!endOfStream) break@loop
                        }
                        outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                            if (!muxerStarted) {
                                videoTrackIndex = muxer.addTrack(encoder.outputFormat)
                                if (audioPair != null) {
                                    audioTrackIndex = muxer.addTrack(audioPair.first)
                                }
                                muxer.start()
                                muxerStarted = true
                            }
                        }
                        outIdx >= 0 -> {
                            val encoded = encoder.getOutputBuffer(outIdx)
                            if (encoded != null && (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && bufferInfo.size > 0 && muxerStarted) {
                                encoded.position(bufferInfo.offset)
                                encoded.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(videoTrackIndex, encoded, bufferInfo)
                            }
                            encoder.releaseOutputBuffer(outIdx, false)
                            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break@loop
                        }
                    }
                }
            }

            val discCenterX = width * 0.5f
            val discCenterY = if (aspectMode == PosterAspectMode.STORY_9_16) 620f else 540f
            val discRadius = 175f

            for (frame in 0 until totalFrames) {
                coroutineContext.ensureActive()
                val canvas = inputSurface.lockCanvas(null)
                try {
                    canvas.drawBitmap(staticBg, 0f, 0f, null)

                    val frac = frame.toFloat() / totalFrames.coerceAtLeast(1)
                    val angleDeg = (frame * 1.8f) % 360f

                    // Spinning Vinyl Disc with Cover Art Label
                    canvas.save()
                    canvas.rotate(angleDeg, discCenterX, discCenterY)
                    vinylPaint.color = 0xFF13151D.toInt()
                    canvas.drawCircle(discCenterX, discCenterY, discRadius, vinylPaint)
                    canvas.drawCircle(discCenterX, discCenterY, discRadius * 0.86f, groovePaint)
                    canvas.drawCircle(discCenterX, discCenterY, discRadius * 0.72f, groovePaint)

                    val labelRadius = discRadius * 0.54f
                    if (artBitmap != null) {
                        val path = android.graphics.Path().apply {
                            addCircle(discCenterX, discCenterY, labelRadius, android.graphics.Path.Direction.CW)
                        }
                        canvas.save()
                        canvas.clipPath(path)
                        val rect = RectF(
                            discCenterX - labelRadius,
                            discCenterY - labelRadius,
                            discCenterX + labelRadius,
                            discCenterY + labelRadius
                        )
                        canvas.drawBitmap(artBitmap, null, rect, vinylPaint)
                        canvas.restore()
                    } else {
                        vinylPaint.color = primaryGlowArgb or 0xFF000000.toInt()
                        canvas.drawCircle(discCenterX, discCenterY, labelRadius, vinylPaint)
                    }
                    vinylPaint.color = 0xFF0A0B10.toInt()
                    canvas.drawCircle(discCenterX, discCenterY, 16f, vinylPaint)
                    canvas.restore()

                    // Synced Karaoke Lyric Block
                    val activeLineIdx = ((frac * lines.size).toInt()).coerceIn(0, lines.lastIndex)
                    var yCursor = discCenterY + discRadius + 76f
                    val contentWidth = width - 224
                    val fontSize = when (lines.size) {
                        1 -> 54f
                        2 -> 48f
                        else -> 40f
                    }
                    lines.forEachIndexed { idx, (orig, khmer) ->
                        val isActive = idx == activeLineIdx
                        val isKhmer = containsKhmerScript(orig)
                        val p = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                            color = if (isActive) activeColor else dimColor
                            textSize = if (isActive) fontSize else fontSize * 0.90f
                            typeface = Typeface.create(if (isKhmer) khmerTypeface else frauncesTypeface, Typeface.BOLD)
                        }
                        val layout = StaticLayout.Builder.obtain(orig, 0, orig.length, p, contentWidth)
                            .setAlignment(Layout.Alignment.ALIGN_CENTER)
                            .setMaxLines(2)
                            .setLineSpacing(4f, if (isKhmer) 1.45f else 1.22f)
                            .build()
                        canvas.save()
                        canvas.translate(112f, yCursor)
                        layout.draw(canvas)
                        canvas.restore()
                        yCursor += layout.height + 10f

                        if (includeKhmer && !khmer.isNullOrBlank()) {
                            val kp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                                color = if (isActive) khmerColor else dimColor
                                textSize = 30f
                                typeface = Typeface.create(khmerTypeface, Typeface.NORMAL)
                            }
                            val kl = StaticLayout.Builder.obtain(khmer, 0, khmer.length, kp, contentWidth)
                                .setAlignment(Layout.Alignment.ALIGN_CENTER)
                                .setMaxLines(2)
                                .setLineSpacing(4f, 1.45f)
                                .build()
                            canvas.save()
                            canvas.translate(112f, yCursor)
                            kl.draw(canvas)
                            canvas.restore()
                            yCursor += kl.height + 14f
                        }
                        yCursor += 20f
                    }

                    // Bottom Progress Bar
                    val barY = height - 210f
                    canvas.drawRoundRect(RectF(112f, barY, width - 112f, barY + 10f), 5f, 5f, barBgPaint)
                    canvas.drawRoundRect(
                        RectF(112f, barY, 112f + (width - 224f) * frac.coerceIn(0.02f, 1f), barY + 10f),
                        5f,
                        5f,
                        barFgPaint
                    )
                } finally {
                    inputSurface.unlockCanvasAndPost(canvas)
                }

                drainEncoder(endOfStream = false)

                if (frame % 6 == 0 || frame == totalFrames - 1) {
                    val elapsedMs = (System.currentTimeMillis() - startWallMs).coerceAtLeast(1L)
                    val remainingFrames = (totalFrames - frame - 1).coerceAtLeast(0)
                    val etaSec = ((elapsedMs * remainingFrames) / (frame + 1) / 1000L).toInt()
                    val pct = 0.12f + 0.83f * ((frame + 1f) / totalFrames.toFloat())
                    onProgress(pct.coerceIn(0.12f, 0.95f), etaSec)
                }
            }

            drainEncoder(endOfStream = true)

            // Write pre-encoded faded AAC audio samples
            if (muxerStarted && audioTrackIndex >= 0 && audioPair != null) {
                val aInfo = MediaCodec.BufferInfo()
                for (chunk in audioPair.second) {
                    val bb = ByteBuffer.wrap(chunk.data)
                    aInfo.set(0, chunk.data.size, chunk.ptsUs, chunk.flags)
                    muxer.writeSampleData(audioTrackIndex, bb, aInfo)
                }
            }

            onProgress(1f, 0)
            return@withContext if (outFile.exists() && outFile.length() > 0L) outFile else null
        } catch (ce: CancellationException) {
            outFile.delete()
            throw ce
        } catch (_: Throwable) {
            outFile.delete()
            return@withContext null
        } finally {
            runCatching { staticBg.recycle() }
            runCatching { artBitmap?.recycle() }
            runCatching { inputSurface?.release() }
            runCatching { encoder?.stop(); encoder?.release() }
            runCatching { muxer?.stop(); muxer?.release() }
        }
    }

    private fun extractAndFadeLocalAudioToAac(
        filePath: String,
        startMs: Long,
        durationMs: Long
    ): Pair<MediaFormat, List<EncodedAacChunk>>? {
        if (filePath.isBlank() || filePath.startsWith("http", ignoreCase = true)) return null
        val file = File(filePath)
        if (!file.exists()) return null

        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var audioEncoder: MediaCodec? = null
        return try {
            extractor.setDataSource(file.absolutePath)
            var audioIdx = -1
            var srcFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioIdx = i
                    srcFormat = fmt
                    break
                }
            }
            if (audioIdx < 0 || srcFormat == null) return null
            val srcMime = srcFormat.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = srcFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceIn(8000, 48000)
            val channelCount = srcFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceIn(1, 2)
            val fileDurationUs = if (srcFormat.containsKey(MediaFormat.KEY_DURATION)) {
                srcFormat.getLong(MediaFormat.KEY_DURATION)
            } else {
                durationMs * 1000L
            }
            val targetDurationUs = (durationMs * 1000L).coerceAtLeast(1_000_000L)
            val safeStartUs = (startMs * 1000L).coerceIn(0L, (fileDurationUs - targetDurationUs).coerceAtLeast(0L))

            extractor.selectTrack(audioIdx)
            extractor.seekTo(safeStartUs, MediaExtractor.SEEK_TO_CLOSEST_SYNC)

            decoder = MediaCodec.createDecoderByType(srcMime).apply {
                configure(srcFormat, null, null, 0)
                start()
            }

            val aacFormatReq = MediaFormat.createAudioFormat(MediaFormat.MIMETYPE_AUDIO_AAC, sampleRate, channelCount).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, 192_000)
            }
            audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
                configure(aacFormatReq, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                start()
            }

            val chunks = mutableListOf<EncodedAacChunk>()
            var outputAacFormat: MediaFormat? = null
            val decInfo = MediaCodec.BufferInfo()
            val encInfo = MediaCodec.BufferInfo()
            var decInputDone = false
            var decOutputDone = false
            var encDone = false
            var totalPcmWrittenUs = 0L
            val bytesPerSampleAllCh = 2 * channelCount
            val fadeInUs = 1_200_000L
            val fadeOutUs = 1_500_000L

            while (!encDone) {
                if (!decInputDone) {
                    val inIdx = decoder.dequeueInputBuffer(5_000)
                    if (inIdx >= 0) {
                        val buf = decoder.getInputBuffer(inIdx)!!
                        val read = extractor.readSampleData(buf, 0)
                        val samplePts = extractor.sampleTime
                        if (read < 0 || samplePts > safeStartUs + targetDurationUs + 400_000L) {
                            decoder.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            decInputDone = true
                        } else {
                            decoder.queueInputBuffer(inIdx, 0, read, samplePts, 0)
                            extractor.advance()
                        }
                    }
                }

                if (!decOutputDone) {
                    val outIdx = decoder.dequeueOutputBuffer(decInfo, 5_000)
                    if (outIdx >= 0) {
                        val pcmBuf = decoder.getOutputBuffer(outIdx)
                        if (pcmBuf != null && decInfo.size > 0 && decInfo.presentationTimeUs >= safeStartUs) {
                            val encInIdx = audioEncoder.dequeueInputBuffer(10_000)
                            if (encInIdx >= 0) {
                                val encInBuf = audioEncoder.getInputBuffer(encInIdx)!!
                                encInBuf.clear()
                                val count = minOf(decInfo.size, encInBuf.remaining())
                                val bytes = ByteArray(count)
                                pcmBuf.position(decInfo.offset)
                                pcmBuf.get(bytes, 0, count)

                                val relPtsUs = (decInfo.presentationTimeUs - safeStartUs).coerceAtLeast(0L)
                                val gain = computeFadeGain(relPtsUs, targetDurationUs, fadeInUs, fadeOutUs)
                                if (gain < 0.999f) {
                                    applyPcm16Gain(bytes, gain)
                                }
                                encInBuf.put(bytes)
                                val ptsOutUs = totalPcmWrittenUs
                                val frameSamples = count / bytesPerSampleAllCh.coerceAtLeast(2)
                                totalPcmWrittenUs += (frameSamples * 1_000_000L) / sampleRate
                                val eos = totalPcmWrittenUs >= targetDurationUs
                                audioEncoder.queueInputBuffer(
                                    encInIdx,
                                    0,
                                    count,
                                    ptsOutUs,
                                    if (eos) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0
                                )
                                if (eos) {
                                    decOutputDone = true
                                }
                            }
                        }
                        decoder.releaseOutputBuffer(outIdx, false)
                        if ((decInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0 && !decOutputDone) {
                            val encInIdx = audioEncoder.dequeueInputBuffer(10_000)
                            if (encInIdx >= 0) {
                                audioEncoder.queueInputBuffer(encInIdx, 0, 0, totalPcmWrittenUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            }
                            decOutputDone = true
                        }
                    }
                }

                val encOutIdx = audioEncoder.dequeueOutputBuffer(encInfo, 5_000)
                when {
                    encOutIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        outputAacFormat = audioEncoder.outputFormat
                    }
                    encOutIdx >= 0 -> {
                        val encOutBuf = audioEncoder.getOutputBuffer(encOutIdx)
                        if (encOutBuf != null && (encInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0 && encInfo.size > 0) {
                            val data = ByteArray(encInfo.size)
                            encOutBuf.position(encInfo.offset)
                            encOutBuf.get(data)
                            chunks += EncodedAacChunk(data = data, ptsUs = encInfo.presentationTimeUs, flags = encInfo.flags)
                        }
                        audioEncoder.releaseOutputBuffer(encOutIdx, false)
                        if ((encInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            encDone = true
                        }
                    }
                }
            }
            if (outputAacFormat != null && chunks.isNotEmpty()) {
                outputAacFormat to chunks
            } else null
        } catch (_: Throwable) {
            null
        } finally {
            runCatching { decoder?.stop(); decoder?.release() }
            runCatching { audioEncoder?.stop(); audioEncoder?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun computeFadeGain(ptsUs: Long, totalUs: Long, fadeInUs: Long, fadeOutUs: Long): Float {
        val inGain = if (fadeInUs > 0 && ptsUs < fadeInUs) {
            val t = (ptsUs.toFloat() / fadeInUs.toFloat()).coerceIn(0f, 1f)
            0.5f * (1f - cos(t * PI.toFloat()))
        } else 1f
        val remUs = (totalUs - ptsUs).coerceAtLeast(0L)
        val outGain = if (fadeOutUs > 0 && remUs < fadeOutUs) {
            val t = (remUs.toFloat() / fadeOutUs.toFloat()).coerceIn(0f, 1f)
            0.5f * (1f - cos(t * PI.toFloat()))
        } else 1f
        return minOf(inGain, outGain).coerceIn(0f, 1f)
    }

    private fun applyPcm16Gain(bytes: ByteArray, gain: Float) {
        val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
        val sb = bb.asShortBuffer()
        for (i in 0 until sb.limit()) {
            val scaled = (sb.get(i).toFloat() * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            sb.put(i, scaled.toShort())
        }
    }

    suspend fun saveVideoToMoviesGallery(context: Context, videoFile: File, titleSlug: String): Boolean =
        withContext(Dispatchers.IO) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return@withContext false
            runCatching {
                val cleanSlug = titleSlug.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "lyric" }
                val fileName = "TEWW_LyricVideo_${cleanSlug}_${System.currentTimeMillis()}.mp4"
                val values = ContentValues().apply {
                    put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
                    put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/TEWW Music")
                    put(MediaStore.Video.Media.IS_PENDING, 1)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return@runCatching false
                resolver.openOutputStream(uri)?.use { os ->
                    videoFile.inputStream().use { ins -> ins.copyTo(os) }
                }
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            }.getOrDefault(false)
        }

    fun getShareUri(context: Context, videoFile: File): Uri? =
        runCatching { FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", videoFile) }.getOrNull()
}

@Composable
fun LyricPosterMakerSheet(
    song: SongEntity,
    rawLyrics: String?,
    khmerTranslation: KhmerLyricsTranslation?,
    khmerFontOption: KhmerFontOption,
    initialLineIndex: Int,
    primaryGlow: Color,
    secondaryGlow: Color,
    onShowToast: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val c = LocalTewwColors.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(onBack = onDismiss)

    val parsed = remember(rawLyrics) { LyricsParser.parse(rawLyrics) }
    val defaultSelection = remember(parsed.lines.size, initialLineIndex) {
        if (parsed.lines.isEmpty()) emptySet()
        else {
            val start = initialLineIndex.coerceIn(0, parsed.lines.lastIndex)
            val end = (start + 1).coerceAtMost(parsed.lines.lastIndex)
            (start..end).toSet()
        }
    }
    var selectedIndices by remember(song.id, rawLyrics) { mutableStateOf(defaultSelection) }
    var selectedTheme by remember { mutableStateOf(LyricPosterTheme.FROSTED_GLASS) }
    var aspectMode by remember { mutableStateOf(PosterAspectMode.PORTRAIT_4_5) }
    var exportMode by remember { mutableStateOf(ExportStudioMode.PNG_POSTER) }
    var clipDurationSec by remember { mutableIntStateOf(15) }
    var includeKhmer by remember(khmerTranslation) { mutableStateOf(khmerTranslation != null) }
    var includeWatermark by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }
    var renderProgress by remember { mutableFloatStateOf(0f) }
    var renderEtaSec by remember { mutableIntStateOf(0) }
    var activeExportJob by remember { mutableStateOf<Job?>(null) }

    val orderedPairs = remember(selectedIndices, parsed.lines, khmerTranslation) {
        selectedIndices.sorted().mapNotNull { idx ->
            parsed.lines.getOrNull(idx)?.let { line ->
                line.text to khmerTranslation?.resolveForLine(idx, line.text)
            }
        }.ifEmpty {
            listOf("\"${song.title}\" — ${song.artist}" to null)
        }
    }
    val clipStartMs = remember(selectedIndices, parsed.lines) {
        val firstIdx = selectedIndices.minOrNull() ?: 0
        parsed.lines.getOrNull(firstIdx)?.timeMs?.coerceAtLeast(0L) ?: 0L
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.60f))
            .clickable(onClick = {
                activeExportJob?.cancel()
                onDismiss()
            })
            .testTag("lyric_poster_sheet"),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = c.cardOpaque,
            border = BorderStroke(1.dp, c.glassHighlight)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(c.border)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (exportMode == ExportStudioMode.MP4_VIDEO) Icons.Rounded.Movie else Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Share Studio",
                                style = MaterialTheme.typography.titleLarge,
                                color = c.text
                            )
                            Text(
                                text = "PNG Poster or 1080p MP4 Reel · up to 4 lines",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable {
                                activeExportJob?.cancel()
                                onDismiss()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        CloseIcon(tint = c.muted, size = 18.dp)
                    }
                }

                // Mode Switcher: PNG Poster | 1080p MP4 Video
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ExportStudioMode.entries.forEach { mode ->
                        val active = exportMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (active) c.accent else c.segmentedBg)
                                .border(1.dp, if (active) c.accent else c.border, RoundedCornerShape(14.dp))
                                .clickable(enabled = !isExporting) {
                                    exportMode = mode
                                    if (mode == ExportStudioMode.MP4_VIDEO) aspectMode = PosterAspectMode.STORY_9_16
                                }
                                .padding(vertical = 8.dp)
                                .testTag("studio_mode_${mode.id}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (active) c.onAccent else c.text
                            )
                        }
                    }
                }

                // Aspect & Duration chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosterAspectMode.entries.forEach { aspect ->
                        val active = aspect == aspectMode
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.softTint else c.segmentedBg)
                                .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                .clickable(enabled = !isExporting) { aspectMode = aspect }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = aspect.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (active) c.accent else c.text
                            )
                        }
                    }
                    if (exportMode == ExportStudioMode.MP4_VIDEO) {
                        listOf(10, 15, 20, 30).forEach { sec ->
                            val active = clipDurationSec == sec
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (active) c.softTint else c.segmentedBg)
                                    .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                    .clickable(enabled = !isExporting) { clipDurationSec = sec }
                                    .padding(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "${sec}s",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (active) c.accent else c.text
                                )
                            }
                        }
                    }
                }

                // Live scaled preview card
                LyricPosterPreviewCard(
                    song = song,
                    lines = orderedPairs,
                    includeKhmer = includeKhmer,
                    includeWatermark = includeWatermark,
                    theme = selectedTheme,
                    khmerFontOption = khmerFontOption,
                    primaryGlow = primaryGlow,
                    secondaryGlow = secondaryGlow,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .fillMaxWidth(if (aspectMode == PosterAspectMode.STORY_9_16) 0.42f else 0.58f)
                        .aspectRatio(aspectMode.ratioFloat)
                )

                // Theme picker chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LyricPosterTheme.entries.forEach { theme ->
                        val active = theme == selectedTheme
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) c.accent else c.segmentedBg)
                                .border(1.dp, if (active) c.accent else c.border, CircleShape)
                                .clickable { selectedTheme = theme }
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("poster_theme_${theme.id}")
                        ) {
                            Text(
                                text = theme.displayName,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (active) c.onAccent else c.text
                            )
                        }
                    }
                }

                // Quick options row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (khmerTranslation != null) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (includeKhmer) c.softTint else c.segmentedBg)
                                .border(1.dp, if (includeKhmer) c.accent else c.border, RoundedCornerShape(14.dp))
                                .clickable { includeKhmer = !includeKhmer }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Include ខ្មែរ",
                                style = khmerSafeTextStyle(khmerFontOption, 12.sp, FontWeight.SemiBold),
                                color = if (includeKhmer) c.accent else c.text
                            )
                            if (includeKhmer) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (includeWatermark) c.softTint else c.segmentedBg)
                            .border(1.dp, if (includeWatermark) c.accent else c.border, RoundedCornerShape(14.dp))
                            .clickable { includeWatermark = !includeWatermark }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "TEWW Badge",
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = if (includeWatermark) c.accent else c.text
                        )
                        if (includeWatermark) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                        }
                    }
                }

                // Selectable Lyric lines list
                if (parsed.lines.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 148.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(c.bg.copy(alpha = 0.55f))
                            .border(1.dp, c.border, RoundedCornerShape(18.dp)),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        itemsIndexed(parsed.lines, key = { idx, l -> "poster_${idx}_${l.timeMs}" }) { index, line ->
                            val selected = index in selectedIndices
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) c.softTint else Color.Transparent)
                                    .clickable {
                                        selectedIndices = if (selected) {
                                            if (selectedIndices.size > 1) selectedIndices - index else selectedIndices
                                        } else {
                                            if (selectedIndices.size < 4) selectedIndices + index
                                            else (selectedIndices.drop(1) + index).toSet()
                                        }
                                    }
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(18.dp)
                                        .clip(CircleShape)
                                        .background(if (selected) c.accent else c.segmentedBg)
                                        .border(1.dp, if (selected) c.accent else c.border, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(Icons.Rounded.Check, contentDescription = null, tint = c.onAccent, modifier = Modifier.size(12.dp))
                                    }
                                }
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                    ),
                                    color = if (selected) c.accent else c.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Live Render Progress & ETA Bar (for MP4 rendering)
                if (isExporting && exportMode == ExportStudioMode.MP4_VIDEO) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(c.softTint)
                            .border(1.dp, c.accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Rendering 1080p MP4 · ${(renderProgress * 100).toInt()}% · ETA ${renderEtaSec}s",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = c.accent
                            )
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.cardOpaque)
                                    .clickable {
                                        activeExportJob?.cancel()
                                        activeExportJob = null
                                        isExporting = false
                                        onShowToast("MP4 render cancelled")
                                    }
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("studio_cancel_render")
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Close, contentDescription = null, tint = c.text, modifier = Modifier.size(13.dp))
                                    Text("Cancel", style = MaterialTheme.typography.labelSmall, color = c.text)
                                }
                            }
                        }
                        LinearProgressIndicator(
                            progress = { renderProgress.coerceIn(0f, 1f) },
                            color = c.accent,
                            trackColor = c.border,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(CircleShape)
                        )
                    }
                }

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialSecondaryButton(
                        text = if (exportMode == ExportStudioMode.MP4_VIDEO) "Save MP4" else "Save PNG",
                        enabled = !isExporting,
                        onClick = {
                            if (isExporting) return@EditorialSecondaryButton
                            isExporting = true
                            renderProgress = 0f
                            renderEtaSec = clipDurationSec
                            activeExportJob = scope.launch {
                                try {
                                    if (exportMode == ExportStudioMode.PNG_POSTER) {
                                        val bmp = withContext(Dispatchers.Default) {
                                            LyricCardBitmapRenderer.renderPosterBitmap(
                                                context = context,
                                                song = song,
                                                selectedLines = orderedPairs,
                                                includeKhmer = includeKhmer,
                                                includeWatermark = includeWatermark,
                                                theme = selectedTheme,
                                                khmerFontOption = khmerFontOption,
                                                primaryGlowArgb = primaryGlow.toArgb(),
                                                secondaryGlowArgb = secondaryGlow.toArgb(),
                                                aspectMode = aspectMode
                                            )
                                        }
                                        val saved = LyricCardBitmapRenderer.saveToPicturesGallery(context, bmp, song.title)
                                        if (!saved) {
                                            val uri = LyricCardBitmapRenderer.exportToShareUri(context, bmp, song.title)
                                            bmp.recycle()
                                            if (uri != null) launchPngShareIntent(context, uri, song.title)
                                            else onShowToast("Could not export lyric card")
                                        } else {
                                            bmp.recycle()
                                            onShowToast("Saved lyric poster to Pictures/TEWW Music")
                                        }
                                    } else {
                                        val mp4File = TewwMp4LyricVideoRenderer.renderMp4Clip(
                                            context = context,
                                            song = song,
                                            selectedLines = orderedPairs,
                                            includeKhmer = includeKhmer,
                                            includeWatermark = includeWatermark,
                                            theme = selectedTheme,
                                            khmerFontOption = khmerFontOption,
                                            primaryGlowArgb = primaryGlow.toArgb(),
                                            secondaryGlowArgb = secondaryGlow.toArgb(),
                                            aspectMode = aspectMode,
                                            durationSeconds = clipDurationSec,
                                            clipStartMs = clipStartMs,
                                            onProgress = { pct, eta ->
                                                renderProgress = pct
                                                renderEtaSec = eta
                                            }
                                        )
                                        if (mp4File != null) {
                                            val saved = TewwMp4LyricVideoRenderer.saveVideoToMoviesGallery(context, mp4File, song.title)
                                            if (saved) {
                                                onShowToast("Saved ${clipDurationSec}s MP4 to Movies/TEWW Music")
                                            } else {
                                                val uri = TewwMp4LyricVideoRenderer.getShareUri(context, mp4File)
                                                if (uri != null) launchMp4ShareIntent(context, uri, song.title)
                                                else onShowToast("Could not export MP4 video")
                                            }
                                        } else {
                                            onShowToast("Device encoder could not export MP4")
                                        }
                                    }
                                } finally {
                                    isExporting = false
                                    activeExportJob = null
                                }
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("poster_save_button")
                    )

                    Box(
                        modifier = Modifier
                            .weight(1.25f)
                            .height(50.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(primaryGlow, secondaryGlow)))
                            .clickable(enabled = !isExporting) {
                                isExporting = true
                                renderProgress = 0f
                                renderEtaSec = clipDurationSec
                                activeExportJob = scope.launch {
                                    try {
                                        if (exportMode == ExportStudioMode.PNG_POSTER) {
                                            val bmp = withContext(Dispatchers.Default) {
                                                LyricCardBitmapRenderer.renderPosterBitmap(
                                                    context = context,
                                                    song = song,
                                                    selectedLines = orderedPairs,
                                                    includeKhmer = includeKhmer,
                                                    includeWatermark = includeWatermark,
                                                    theme = selectedTheme,
                                                    khmerFontOption = khmerFontOption,
                                                    primaryGlowArgb = primaryGlow.toArgb(),
                                                    secondaryGlowArgb = secondaryGlow.toArgb(),
                                                    aspectMode = aspectMode
                                                )
                                            }
                                            val uri = LyricCardBitmapRenderer.exportToShareUri(context, bmp, song.title)
                                            bmp.recycle()
                                            if (uri != null) launchPngShareIntent(context, uri, song.title)
                                            else onShowToast("Could not share lyric poster")
                                        } else {
                                            val mp4File = TewwMp4LyricVideoRenderer.renderMp4Clip(
                                                context = context,
                                                song = song,
                                                selectedLines = orderedPairs,
                                                includeKhmer = includeKhmer,
                                                includeWatermark = includeWatermark,
                                                theme = selectedTheme,
                                                khmerFontOption = khmerFontOption,
                                                primaryGlowArgb = primaryGlow.toArgb(),
                                                secondaryGlowArgb = secondaryGlow.toArgb(),
                                                aspectMode = aspectMode,
                                                durationSeconds = clipDurationSec,
                                                clipStartMs = clipStartMs,
                                                onProgress = { pct, eta ->
                                                    renderProgress = pct
                                                    renderEtaSec = eta
                                                }
                                            )
                                            val uri = mp4File?.let { TewwMp4LyricVideoRenderer.getShareUri(context, it) }
                                            if (uri != null) launchMp4ShareIntent(context, uri, song.title)
                                            else onShowToast("Could not render MP4 video")
                                        }
                                    } finally {
                                        isExporting = false
                                        activeExportJob = null
                                    }
                                }
                            }
                            .testTag("poster_share_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isExporting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (exportMode == ExportStudioMode.MP4_VIDEO) "Share MP4" else "Share Poster",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LyricPosterPreviewCard(
    song: SongEntity,
    lines: List<Pair<String, String?>>,
    includeKhmer: Boolean,
    includeWatermark: Boolean,
    theme: LyricPosterTheme,
    khmerFontOption: KhmerFontOption,
    primaryGlow: Color,
    secondaryGlow: Color,
    modifier: Modifier = Modifier
) {
    val bgBrush = when (theme) {
        LyricPosterTheme.FROSTED_GLASS -> Brush.linearGradient(
            listOf(primaryGlow.copy(alpha = 0.55f), Color(0xFF141B30), secondaryGlow.copy(alpha = 0.35f))
        )
        LyricPosterTheme.POP_STICKER -> Brush.verticalGradient(
            listOf(Color(0xFFFBF6EA), Color(0xFFEDE4FF), Color(0xFFDDD3FF))
        )
        LyricPosterTheme.VINYL_GOLD -> Brush.verticalGradient(
            listOf(Color(0xFF1E170E), Color(0xFF110C07), Color(0xFF070503))
        )
        LyricPosterTheme.SWISS_MONO -> Brush.verticalGradient(
            listOf(Color(0xFFF7F7F4), Color(0xFFF7F7F4))
        )
    }
    val textColor = when (theme) {
        LyricPosterTheme.FROSTED_GLASS -> Color.White
        LyricPosterTheme.POP_STICKER -> Color(0xFF14121F)
        LyricPosterTheme.VINYL_GOLD -> Color(0xFFFFF4DC)
        LyricPosterTheme.SWISS_MONO -> Color(0xFF0B0B0C)
    }
    val mutedColor = when (theme) {
        LyricPosterTheme.FROSTED_GLASS -> Color(0xFFD2DAEC)
        LyricPosterTheme.POP_STICKER -> Color(0xFF47415C)
        LyricPosterTheme.VINYL_GOLD -> Color(0xFFCDB994)
        LyricPosterTheme.SWISS_MONO -> Color(0xFF56565C)
    }
    val borderColor = when (theme) {
        LyricPosterTheme.FROSTED_GLASS -> Color.White.copy(alpha = 0.32f)
        LyricPosterTheme.POP_STICKER -> Color(0xFF14121F)
        LyricPosterTheme.VINYL_GOLD -> Color(0x88E5C06E)
        LyricPosterTheme.SWISS_MONO -> Color(0xFF0B0B0C)
    }
    val corner = if (theme == LyricPosterTheme.SWISS_MONO) 4.dp else 20.dp

    Column(
        modifier = modifier
            .then(
                if (theme == LyricPosterTheme.POP_STICKER) {
                    Modifier.drawBehind {
                        drawRoundRect(
                            color = Color(0xFF14121F),
                            topLeft = Offset(4.dp.toPx(), 4.dp.toPx()),
                            size = size,
                            cornerRadius = CornerRadius(20.dp.toPx(), 20.dp.toPx())
                        )
                    }
                } else Modifier
            )
            .clip(RoundedCornerShape(corner))
            .background(bgBrush)
            .border(if (theme == LyricPosterTheme.POP_STICKER) 2.dp else 1.dp, borderColor, RoundedCornerShape(corner))
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            CoverArtThumb(
                artworkPath = song.artworkPath,
                hue = song.hue,
                size = 42.dp,
                cornerRadius = if (theme == LyricPosterTheme.SWISS_MONO) 2.dp else 10.dp
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = song.title,
                    style = titleStyleForText(song.title, MaterialTheme.typography.titleMedium.copy(fontSize = 13.sp, fontWeight = FontWeight.Bold)),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = song.artist,
                    style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 0.sp),
                    color = mutedColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f).padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically)
        ) {
            lines.take(4).forEachIndexed { idx, (orig, khmer) ->
                val isFirstPop = theme == LyricPosterTheme.POP_STICKER && idx == 0
                Column(
                    modifier = if (isFirstPop) {
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFFD8FF48))
                            .border(1.5.dp, Color(0xFF14121F), RoundedCornerShape(10.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    } else Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = orig,
                        style = titleStyleForText(
                            orig,
                            MaterialTheme.typography.titleMedium.copy(
                                fontSize = if (lines.size <= 2) 14.sp else 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        ),
                        color = textColor,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (includeKhmer && !khmer.isNullOrBlank()) {
                        Text(
                            text = khmer,
                            style = khmerSafeTextStyle(khmerFontOption, 10.sp, FontWeight.Medium),
                            color = if (theme == LyricPosterTheme.VINYL_GOLD) Color(0xFFE5C06E)
                            else if (theme == LyricPosterTheme.FROSTED_GLASS) primaryGlow
                            else mutedColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (includeWatermark) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(
                            when (theme) {
                                LyricPosterTheme.POP_STICKER -> Color(0xFF14121F)
                                LyricPosterTheme.SWISS_MONO -> Color(0xFF0B0B0C)
                                LyricPosterTheme.VINYL_GOLD -> Color(0x33E5C06E)
                                LyricPosterTheme.FROSTED_GLASS -> Color.White.copy(alpha = 0.18f)
                            }
                        )
                        .padding(horizontal = 8.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = "TEWW MUSIC",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                        color = when (theme) {
                            LyricPosterTheme.POP_STICKER -> Color(0xFFD8FF48)
                            LyricPosterTheme.VINYL_GOLD -> Color(0xFFE5C06E)
                            else -> Color.White
                        }
                    )
                }
                Text(
                    text = song.formatLabel.ifBlank { "HI-FI" },
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 8.sp,
                        fontFamily = if (theme == LyricPosterTheme.SWISS_MONO) FontFamily.Monospace else null
                    ),
                    color = mutedColor
                )
            }
        }
    }
}

private fun launchPngShareIntent(context: Context, uri: Uri, title: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "$title — TEWW Music")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(shareIntent, "Share Lyric Poster").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}

private fun launchMp4ShareIntent(context: Context, uri: Uri, title: String) {
    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = "video/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, "$title — TEWW Music Lyric Video")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(shareIntent, "Share Lyric Video").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(chooser) }
}
