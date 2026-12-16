package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Custom thin-stroke editorial icons (1.8dp stroke, rounded caps and joins)
 * designed exclusively for TEWW Music.
 */

private fun Modifier.iconSemantics(desc: String?): Modifier =
    if (desc != null) semantics {
        contentDescription = desc
        role = Role.Image
    } else this

@Composable
fun HomeIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    filled: Boolean = false,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.46f)
            lineTo(w * 0.50f, h * 0.16f)
            lineTo(w * 0.86f, h * 0.46f)
            moveTo(w * 0.22f, h * 0.42f)
            lineTo(w * 0.22f, h * 0.84f)
            lineTo(w * 0.78f, h * 0.84f)
            lineTo(w * 0.78f, h * 0.42f)
        }
        if (filled) {
            val fillHouse = Path().apply {
                moveTo(w * 0.16f, h * 0.46f)
                lineTo(w * 0.50f, h * 0.17f)
                lineTo(w * 0.84f, h * 0.46f)
                lineTo(w * 0.78f, h * 0.46f)
                lineTo(w * 0.78f, h * 0.84f)
                lineTo(w * 0.22f, h * 0.84f)
                lineTo(w * 0.22f, h * 0.46f)
                close()
            }
            drawPath(fillHouse, color = tint.copy(alpha = 0.28f), style = Fill)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun SearchIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    filled: Boolean = false,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = (if (filled) 2.1 else 1.8).dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.30f
        val center = Offset(w * 0.44f, h * 0.44f)

        if (filled) {
            drawCircle(color = tint.copy(alpha = 0.26f), radius = r, center = center)
        }
        drawCircle(color = tint, radius = r, center = center, style = stroke)
        drawLine(
            color = tint,
            start = Offset(center.x + r * 0.72f, center.y + r * 0.72f),
            end = Offset(w * 0.86f, h * 0.86f),
            strokeWidth = sw,
            cap = StrokeCap.Round
        )
    }
}

@Composable
fun LibraryIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    filled: Boolean = false,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = (if (filled) 2.4 else 1.8).dp.toPx()
        val w = this.size.width
        val h = this.size.height

        if (filled) {
            drawRoundRect(
                color = tint.copy(alpha = 0.25f),
                topLeft = Offset(w * 0.16f, h * 0.18f),
                size = Size(w * 0.30f, h * 0.66f),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
        }
        drawLine(tint, Offset(w * 0.20f, h * 0.20f), Offset(w * 0.20f, h * 0.82f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.42f, h * 0.20f), Offset(w * 0.42f, h * 0.82f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.62f, h * 0.24f), Offset(w * 0.82f, h * 0.82f), sw, StrokeCap.Round)
    }
}

@Composable
fun SettingsIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.11f

        // Top slider
        drawLine(tint, Offset(w * 0.14f, h * 0.34f), Offset(w * 0.50f, h * 0.34f), sw, StrokeCap.Round)
        drawCircle(tint, radius = r, center = Offset(w * 0.62f, h * 0.34f), style = stroke)
        drawLine(tint, Offset(w * 0.74f, h * 0.34f), Offset(w * 0.86f, h * 0.34f), sw, StrokeCap.Round)

        // Bottom slider
        drawLine(tint, Offset(w * 0.14f, h * 0.68f), Offset(w * 0.26f, h * 0.68f), sw, StrokeCap.Round)
        drawCircle(tint, radius = r, center = Offset(w * 0.38f, h * 0.68f), style = stroke)
        drawLine(tint, Offset(w * 0.50f, h * 0.68f), Offset(w * 0.86f, h * 0.68f), sw, StrokeCap.Round)
    }
}

@Composable
fun HeartIcon(
    tint: Color,
    filled: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val w = this.size.width
        val h = this.size.height

        val path = Path().apply {
            moveTo(w * 0.50f, h * 0.83f)
            cubicTo(w * 0.18f, h * 0.62f, w * 0.12f, h * 0.38f, w * 0.26f, h * 0.24f)
            cubicTo(w * 0.36f, h * 0.15f, w * 0.47f, h * 0.22f, w * 0.50f, h * 0.31f)
            cubicTo(w * 0.53f, h * 0.22f, w * 0.64f, h * 0.15f, w * 0.74f, h * 0.24f)
            cubicTo(w * 0.88f, h * 0.38f, w * 0.82f, h * 0.62f, w * 0.50f, h * 0.83f)
            close()
        }
        if (filled) {
            drawPath(path, color = tint)
        } else {
            drawPath(
                path,
                color = tint,
                style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun PlayIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    filled: Boolean = true,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.30f, h * 0.20f)
            lineTo(w * 0.82f, h * 0.50f)
            lineTo(w * 0.30f, h * 0.80f)
            close()
        }
        if (filled) {
            drawPath(path, color = tint)
        } else {
            drawPath(
                path,
                color = tint,
                style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
    }
}

@Composable
fun PauseIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val w = this.size.width
        val h = this.size.height
        val barW = w * 0.18f
        val barH = h * 0.60f
        val r = CornerRadius(barW * 0.45f, barW * 0.45f)
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.25f, h * 0.20f),
            size = Size(barW, barH),
            cornerRadius = r
        )
        drawRoundRect(
            color = tint,
            topLeft = Offset(w * 0.57f, h * 0.20f),
            size = Size(barW, barH),
            cornerRadius = r
        )
    }
}

@Composable
fun SkipPrevIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.9.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        drawLine(tint, Offset(w * 0.22f, h * 0.24f), Offset(w * 0.22f, h * 0.76f), sw, StrokeCap.Round)
        val path = Path().apply {
            moveTo(w * 0.78f, h * 0.24f)
            lineTo(w * 0.36f, h * 0.50f)
            lineTo(w * 0.78f, h * 0.76f)
            close()
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun SkipNextIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 26.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.9.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        drawLine(tint, Offset(w * 0.78f, h * 0.24f), Offset(w * 0.78f, h * 0.76f), sw, StrokeCap.Round)
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.24f)
            lineTo(w * 0.64f, h * 0.50f)
            lineTo(w * 0.22f, h * 0.76f)
            close()
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun ChevronDownIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.38f)
            lineTo(w * 0.50f, h * 0.64f)
            lineTo(w * 0.76f, h * 0.38f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun ChevronUpIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.24f, h * 0.62f)
            lineTo(w * 0.50f, h * 0.36f)
            lineTo(w * 0.76f, h * 0.62f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun ChevronRightIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.38f, h * 0.24f)
            lineTo(w * 0.64f, h * 0.50f)
            lineTo(w * 0.38f, h * 0.76f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun ChevronLeftIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val path = Path().apply {
            moveTo(w * 0.62f, h * 0.24f)
            lineTo(w * 0.36f, h * 0.50f)
            lineTo(w * 0.62f, h * 0.76f)
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun PlusIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawLine(tint, Offset(w * 0.50f, h * 0.20f), Offset(w * 0.50f, h * 0.80f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.20f, h * 0.50f), Offset(w * 0.80f, h * 0.50f), sw, StrokeCap.Round)
    }
}

@Composable
fun LinkIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        val leftLoop = Path().apply {
            moveTo(w * 0.44f, h * 0.64f)
            lineTo(w * 0.34f, h * 0.74f)
            cubicTo(w * 0.25f, h * 0.83f, w * 0.14f, h * 0.72f, w * 0.23f, h * 0.63f)
            lineTo(w * 0.35f, h * 0.51f)
            cubicTo(w * 0.42f, h * 0.44f, w * 0.50f, h * 0.46f, w * 0.54f, h * 0.50f)
        }
        val rightLoop = Path().apply {
            moveTo(w * 0.56f, h * 0.36f)
            lineTo(w * 0.66f, h * 0.26f)
            cubicTo(w * 0.75f, h * 0.17f, w * 0.86f, h * 0.28f, w * 0.77f, h * 0.37f)
            lineTo(w * 0.65f, h * 0.49f)
            cubicTo(w * 0.58f, h * 0.56f, w * 0.50f, h * 0.54f, w * 0.46f, h * 0.50f)
        }
        drawPath(leftLoop, color = tint, style = stroke)
        drawPath(rightLoop, color = tint, style = stroke)
    }
}

@Composable
fun ListIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawLine(tint, Offset(w * 0.20f, h * 0.30f), Offset(w * 0.80f, h * 0.30f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.20f, h * 0.52f), Offset(w * 0.80f, h * 0.52f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.20f, h * 0.74f), Offset(w * 0.58f, h * 0.74f), sw, StrokeCap.Round)
    }
}

@Composable
fun FolderIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 28.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        val path = Path().apply {
            moveTo(w * 0.14f, h * 0.28f)
            lineTo(w * 0.14f, h * 0.76f)
            lineTo(w * 0.86f, h * 0.76f)
            lineTo(w * 0.86f, h * 0.34f)
            lineTo(w * 0.48f, h * 0.34f)
            lineTo(w * 0.39f, h * 0.24f)
            lineTo(w * 0.18f, h * 0.24f)
            close()
        }
        drawPath(path, color = tint, style = stroke)
    }
}

@Composable
fun ArrowUpRightIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        drawLine(tint, Offset(w * 0.28f, h * 0.72f), Offset(w * 0.72f, h * 0.28f), sw, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.38f, h * 0.28f)
            lineTo(w * 0.72f, h * 0.28f)
            lineTo(w * 0.72f, h * 0.62f)
        }
        drawPath(head, color = tint, style = stroke)
    }
}

@Composable
fun CloseIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawLine(tint, Offset(w * 0.24f, h * 0.24f), Offset(w * 0.76f, h * 0.76f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.24f), Offset(w * 0.24f, h * 0.76f), sw, StrokeCap.Round)
    }
}

@Composable
fun TrashIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.38f, h * 0.18f), Offset(w * 0.62f, h * 0.18f), sw, StrokeCap.Round)
        val body = Path().apply {
            moveTo(w * 0.26f, h * 0.28f)
            lineTo(w * 0.30f, h * 0.82f)
            lineTo(w * 0.70f, h * 0.82f)
            lineTo(w * 0.74f, h * 0.28f)
        }
        drawPath(body, color = tint, style = stroke)
    }
}

@Composable
fun MusicNoteSmallIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp
) {
    Canvas(modifier = modifier.size(size)) {
        val sw = 1.6.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        drawLine(tint, Offset(w * 0.42f, h * 0.70f), Offset(w * 0.42f, h * 0.26f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.74f, h * 0.62f), Offset(w * 0.74f, h * 0.20f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.42f, h * 0.26f), Offset(w * 0.74f, h * 0.20f), sw, StrokeCap.Round)
        drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.32f, h * 0.72f), style = stroke)
        drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.64f, h * 0.64f), style = stroke)
    }
}

@Composable
fun DownloadIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height

        drawLine(tint, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.66f), sw, StrokeCap.Round)
        val arrow = Path().apply {
            moveTo(w * 0.30f, h * 0.48f)
            lineTo(w * 0.50f, h * 0.68f)
            lineTo(w * 0.70f, h * 0.48f)
        }
        drawPath(arrow, color = tint, style = stroke)
        val tray = Path().apply {
            moveTo(w * 0.20f, h * 0.74f)
            lineTo(w * 0.20f, h * 0.84f)
            lineTo(w * 0.80f, h * 0.84f)
            lineTo(w * 0.80f, h * 0.74f)
        }
        drawPath(tray, color = tint, style = stroke)
    }
}

@Composable
fun DiscoverIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        drawCircle(tint, radius = w * 0.36f, center = Offset(w * 0.5f, h * 0.5f), style = stroke)
        val diamond = Path().apply {
            moveTo(w * 0.64f, h * 0.36f)
            lineTo(w * 0.56f, h * 0.56f)
            lineTo(w * 0.36f, h * 0.64f)
            lineTo(w * 0.44f, h * 0.44f)
            close()
        }
        drawPath(diamond, color = tint, style = stroke)
    }
}

@Composable
fun ProfileIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    filled: Boolean = false,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        if (filled) {
            drawCircle(tint.copy(alpha = 0.28f), radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.32f))
        }
        drawCircle(tint, radius = w * 0.16f, center = Offset(w * 0.50f, h * 0.32f), style = stroke)
        val shoulders = Path().apply {
            moveTo(w * 0.20f, h * 0.82f)
            cubicTo(w * 0.22f, h * 0.60f, w * 0.78f, h * 0.60f, w * 0.80f, h * 0.82f)
        }
        if (filled) {
            val fillShoulders = Path().apply {
                moveTo(w * 0.20f, h * 0.82f)
                cubicTo(w * 0.22f, h * 0.60f, w * 0.78f, h * 0.60f, w * 0.80f, h * 0.82f)
                close()
            }
            drawPath(fillShoulders, color = tint.copy(alpha = 0.28f), style = Fill)
        }
        drawPath(shoulders, color = tint, style = stroke)
    }
}

@Composable
fun ShuffleIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val p1 = Path().apply {
            moveTo(w * 0.16f, h * 0.30f)
            lineTo(w * 0.36f, h * 0.30f)
            lineTo(w * 0.64f, h * 0.70f)
            lineTo(w * 0.84f, h * 0.70f)
        }
        val p2 = Path().apply {
            moveTo(w * 0.16f, h * 0.70f)
            lineTo(w * 0.36f, h * 0.70f)
            lineTo(w * 0.64f, h * 0.30f)
            lineTo(w * 0.84f, h * 0.30f)
        }
        drawPath(p1, tint, style = stroke)
        drawPath(p2, tint, style = stroke)
        // Arrow heads
        drawLine(tint, Offset(w * 0.74f, h * 0.20f), Offset(w * 0.84f, h * 0.30f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.74f, h * 0.40f), Offset(w * 0.84f, h * 0.30f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.74f, h * 0.60f), Offset(w * 0.84f, h * 0.70f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.74f, h * 0.80f), Offset(w * 0.84f, h * 0.70f), sw, StrokeCap.Round)
    }
}

@Composable
fun RepeatIcon(
    tint: Color,
    repeatOne: Boolean = false,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val top = Path().apply {
            moveTo(w * 0.18f, h * 0.46f)
            lineTo(w * 0.18f, h * 0.32f)
            lineTo(w * 0.80f, h * 0.32f)
        }
        val bottom = Path().apply {
            moveTo(w * 0.82f, h * 0.54f)
            lineTo(w * 0.82f, h * 0.68f)
            lineTo(w * 0.20f, h * 0.68f)
        }
        drawPath(top, tint, style = stroke)
        drawPath(bottom, tint, style = stroke)
        drawLine(tint, Offset(w * 0.70f, h * 0.22f), Offset(w * 0.80f, h * 0.32f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.70f, h * 0.42f), Offset(w * 0.80f, h * 0.32f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.30f, h * 0.58f), Offset(w * 0.20f, h * 0.68f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.30f, h * 0.78f), Offset(w * 0.20f, h * 0.68f), sw, StrokeCap.Round)
        if (repeatOne) {
            drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.50f))
        }
    }
}

@Composable
fun QueueIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.18f, h * 0.72f), Offset(w * 0.56f, h * 0.72f), sw, StrokeCap.Round)
        val tri = Path().apply {
            moveTo(w * 0.68f, h * 0.62f)
            lineTo(w * 0.86f, h * 0.72f)
            lineTo(w * 0.68f, h * 0.82f)
            close()
        }
        drawPath(tri, tint)
    }
}

@Composable
fun TimerIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        drawCircle(tint, radius = w * 0.34f, center = Offset(w * 0.50f, h * 0.54f), style = stroke)
        drawLine(tint, Offset(w * 0.40f, h * 0.14f), Offset(w * 0.60f, h * 0.14f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.50f, h * 0.36f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.54f), Offset(w * 0.64f, h * 0.60f), sw, StrokeCap.Round)
    }
}

@Composable
fun EqualizerIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 2.0.dp.toPx()
        val w = this.size.width
        val h = this.size.height
        drawLine(tint, Offset(w * 0.24f, h * 0.78f), Offset(w * 0.24f, h * 0.42f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.50f, h * 0.78f), Offset(w * 0.50f, h * 0.22f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.76f, h * 0.78f), Offset(w * 0.76f, h * 0.50f), sw, StrokeCap.Round)
    }
}

@Composable
fun ServerIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val cr = CornerRadius(w * 0.10f, w * 0.10f)
        drawRoundRect(tint, Offset(w * 0.16f, h * 0.20f), Size(w * 0.68f, h * 0.24f), cr, style = stroke)
        drawRoundRect(tint, Offset(w * 0.16f, h * 0.56f), Size(w * 0.68f, h * 0.24f), cr, style = stroke)
        drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.30f, h * 0.32f))
        drawCircle(tint, radius = w * 0.045f, center = Offset(w * 0.30f, h * 0.68f))
    }
}

@Composable
fun EditIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.20f, h * 0.80f)
            lineTo(w * 0.24f, h * 0.60f)
            lineTo(w * 0.66f, h * 0.18f)
            lineTo(w * 0.82f, h * 0.34f)
            lineTo(w * 0.40f, h * 0.76f)
            close()
        }
        drawPath(p, tint, style = stroke)
    }
}

@Composable
fun TagReleaseIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        val tag = Path().apply {
            moveTo(w * 0.20f, h * 0.20f)
            lineTo(w * 0.52f, h * 0.20f)
            lineTo(w * 0.84f, h * 0.52f)
            lineTo(w * 0.52f, h * 0.84f)
            lineTo(w * 0.20f, h * 0.52f)
            close()
        }
        drawPath(tag, tint, style = stroke)
        drawCircle(tint, radius = w * 0.055f, center = Offset(w * 0.36f, h * 0.36f))
    }
}

@Composable
fun RefreshIcon(
    tint: Color,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    contentDescription: String? = null
) {
    Canvas(modifier = modifier.size(size).iconSemantics(contentDescription)) {
        val sw = 1.8.dp.toPx()
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
        val w = this.size.width
        val h = this.size.height
        drawArc(
            color = tint,
            startAngle = -50f,
            sweepAngle = 290f,
            useCenter = false,
            topLeft = Offset(w * 0.20f, h * 0.20f),
            size = Size(w * 0.60f, h * 0.60f),
            style = stroke
        )
        drawLine(tint, Offset(w * 0.68f, h * 0.16f), Offset(w * 0.74f, h * 0.32f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.58f, h * 0.30f), Offset(w * 0.74f, h * 0.32f), sw, StrokeCap.Round)
    }
}

