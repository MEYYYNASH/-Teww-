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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class LyricPosterTheme(
    val id: String,
    val displayName: String
) {
    FROSTED_GLASS("frosted", "Frosted Glass"),
    POP_STICKER("pop", "Pop Sticker"),
    VINYL_GOLD("vinyl", "Vinyl Gold"),
    SWISS_MONO("mono", "Swiss Mono")
}

object LyricCardBitmapRenderer {

    private const val WIDTH = 1080
    private const val HEIGHT = 1350

    fun renderPosterBitmap(
        context: Context,
        song: SongEntity,
        selectedLines: List<Pair<String, String?>>,
        includeKhmer: Boolean,
        includeWatermark: Boolean,
        theme: LyricPosterTheme,
        khmerFontOption: KhmerFontOption,
        primaryGlowArgb: Int,
        secondaryGlowArgb: Int
    ): Bitmap {
        val bmp = Bitmap.createBitmap(WIDTH, HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }

        when (theme) {
            LyricPosterTheme.FROSTED_GLASS -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(),
                    intArrayOf(0xFF0E1424.toInt(), 0xFF141B30.toInt(), 0xFF090D18.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

                val orbPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        WIDTH * 0.22f, HEIGHT * 0.18f, WIDTH * 0.72f,
                        intArrayOf((primaryGlowArgb and 0x00FFFFFF) or 0x66000000, 0x00000000),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(WIDTH * 0.22f, HEIGHT * 0.18f, WIDTH * 0.72f, orbPaint)

                val orb2Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        WIDTH * 0.85f, HEIGHT * 0.80f, WIDTH * 0.65f,
                        intArrayOf((secondaryGlowArgb and 0x00FFFFFF) or 0x55000000, 0x00000000),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(WIDTH * 0.85f, HEIGHT * 0.80f, WIDTH * 0.65f, orb2Paint)

                val glassCard = RectF(64f, 64f, WIDTH - 64f, HEIGHT - 64f)
                val glassFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x36FFFFFF }
                canvas.drawRoundRect(glassCard, 56f, 56f, glassFill)
                strokePaint.color = 0x55FFFFFF
                strokePaint.strokeWidth = 3f
                canvas.drawRoundRect(glassCard, 56f, 56f, strokePaint)
            }

            LyricPosterTheme.POP_STICKER -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, HEIGHT.toFloat(),
                    intArrayOf(0xFFFBF6EA.toInt(), 0xFFEDE4FF.toInt(), 0xFFDDD3FF.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

                val shadowRect = RectF(82f, 84f, WIDTH - 54f, HEIGHT - 54f)
                val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF14121F.toInt() }
                canvas.drawRoundRect(shadowRect, 48f, 48f, shadowPaint)

                val cardRect = RectF(64f, 64f, WIDTH - 74f, HEIGHT - 74f)
                val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFBF6EA.toInt() }
                canvas.drawRoundRect(cardRect, 48f, 48f, cardPaint)
                strokePaint.color = 0xFF14121F.toInt()
                strokePaint.strokeWidth = 7f
                canvas.drawRoundRect(cardRect, 48f, 48f, strokePaint)
            }

            LyricPosterTheme.VINYL_GOLD -> {
                bgPaint.shader = LinearGradient(
                    0f, 0f, 0f, HEIGHT.toFloat(),
                    intArrayOf(0xFF1C160E.toInt(), 0xFF110C07.toInt(), 0xFF070503.toInt()),
                    null,
                    Shader.TileMode.CLAMP
                )
                canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)

                val glow = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        WIDTH * 0.5f, HEIGHT * 0.24f, WIDTH * 0.66f,
                        intArrayOf(0x4DE5C06E, 0x00000000),
                        null,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawCircle(WIDTH * 0.5f, HEIGHT * 0.24f, WIDTH * 0.66f, glow)

                val frame = RectF(64f, 64f, WIDTH - 64f, HEIGHT - 64f)
                strokePaint.color = 0x88E5C06E.toInt()
                strokePaint.strokeWidth = 3f
                canvas.drawRoundRect(frame, 44f, 44f, strokePaint)
            }

            LyricPosterTheme.SWISS_MONO -> {
                bgPaint.color = 0xFFF7F7F4.toInt()
                canvas.drawRect(0f, 0f, WIDTH.toFloat(), HEIGHT.toFloat(), bgPaint)
                val frame = RectF(64f, 64f, WIDTH - 64f, HEIGHT - 64f)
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
        val headerWidth = (WIDTH - 112 - textLeft).coerceAtLeast(300)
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
        canvas.drawLine(112f, divY, WIDTH - 112f, divY, divPaint)

        // Lyric Lines Area
        val contentWidth = WIDTH - 224
        val startY = divY + 56f
        val bottomLimit = HEIGHT - 170f
        var cursorY = startY

        val count = selectedLines.size.coerceIn(1, 4)
        val primaryFontSize = when (count) {
            1 -> 56f
            2 -> 48f
            3 -> 41f
            else -> 36f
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
                val stickerRect = RectF(104f, cursorY - 12f, WIDTH - 104f, cursorY + pillH)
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
            val badgeRect = RectF(112f, HEIGHT - 156f, 390f, HEIGHT - 96f)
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
            canvas.drawText("TEWW MUSIC", 148f, HEIGHT - 117f, footerTextPaint)

            val formatPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = mutedTextColor
                textSize = 24f
                typeface = Typeface.create(interTypeface, Typeface.NORMAL)
                textAlign = Paint.Align.RIGHT
            }
            val tag = song.formatLabel.ifBlank { "HI-FI LYRIC CARD" }
            canvas.drawText(tag, WIDTH - 112f, HEIGHT - 117f, formatPaint)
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

    private fun loadArtworkBitmap(path: String?, targetPx: Int): Bitmap? {
        if (path.isNullOrBlank() || path.startsWith("http", ignoreCase = true)) return null
        val file = File(path)
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val sample = (maxOf(bounds.outWidth, bounds.outHeight) / targetPx).coerceAtLeast(1)
            BitmapFactory.decodeFile(file.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }.getOrNull()
    }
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
    var includeKhmer by remember(khmerTranslation) { mutableStateOf(khmerTranslation != null) }
    var includeWatermark by remember { mutableStateOf(true) }
    var isExporting by remember { mutableStateOf(false) }

    val orderedPairs = remember(selectedIndices, parsed.lines, khmerTranslation) {
        selectedIndices.sorted().mapNotNull { idx ->
            parsed.lines.getOrNull(idx)?.let { line ->
                line.text to khmerTranslation?.resolveForLine(idx, line.text)
            }
        }.ifEmpty {
            listOf("\"${song.title}\" — ${song.artist}" to null)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.60f))
            .clickable(onClick = onDismiss)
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
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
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
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = c.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Lyric Poster Studio",
                                style = MaterialTheme.typography.titleLarge,
                                color = c.text
                            )
                            Text(
                                text = "Select up to 4 lyric lines to design & share",
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.muted
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss),
                        contentAlignment = Alignment.Center
                    ) {
                        CloseIcon(tint = c.muted, size = 18.dp)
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
                        .fillMaxWidth(0.68f)
                        .aspectRatio(4f / 5f)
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

                // Action buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    EditorialSecondaryButton(
                        text = "Save PNG",
                        enabled = !isExporting,
                        onClick = {
                            if (isExporting) return@EditorialSecondaryButton
                            isExporting = true
                            scope.launch {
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
                                        secondaryGlowArgb = secondaryGlow.toArgb()
                                    )
                                }
                                val saved = LyricCardBitmapRenderer.saveToPicturesGallery(context, bmp, song.title)
                                if (!saved) {
                                    val uri = LyricCardBitmapRenderer.exportToShareUri(context, bmp, song.title)
                                    bmp.recycle()
                                    isExporting = false
                                    if (uri != null) {
                                        launchPngShareIntent(context, uri, song.title)
                                    } else {
                                        onShowToast("Could not export lyric card")
                                    }
                                } else {
                                    bmp.recycle()
                                    isExporting = false
                                    onShowToast("Saved lyric poster to Pictures/TEWW Music")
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
                                scope.launch {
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
                                            secondaryGlowArgb = secondaryGlow.toArgb()
                                        )
                                    }
                                    val uri = LyricCardBitmapRenderer.exportToShareUri(context, bmp, song.title)
                                    bmp.recycle()
                                    isExporting = false
                                    if (uri != null) {
                                        launchPngShareIntent(context, uri, song.title)
                                    } else {
                                        onShowToast("Could not share lyric poster")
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
                                    text = "Share Poster",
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
