package com.example.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.R

val FrauncesFontFamily = FontFamily(
    Font(R.font.fraunces, FontWeight.Normal),
    Font(R.font.fraunces, FontWeight.SemiBold),
    Font(R.font.fraunces, FontWeight.Bold)
)

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

// Bundled Full-Unicode Khmer Google Fonts (res/font/)
val KantumruyProFontFamily = FontFamily(
    Font(R.font.kantumruy_pro, FontWeight.Normal),
    Font(R.font.kantumruy_pro, FontWeight.Medium),
    Font(R.font.kantumruy_pro, FontWeight.SemiBold),
    Font(R.font.kantumruy_pro, FontWeight.Bold)
)

val NotoSansKhmerFontFamily = FontFamily(
    Font(R.font.noto_sans_khmer, FontWeight.Normal),
    Font(R.font.noto_sans_khmer, FontWeight.Medium),
    Font(R.font.noto_sans_khmer, FontWeight.SemiBold),
    Font(R.font.noto_sans_khmer, FontWeight.Bold)
)

val KoulenFontFamily = FontFamily(
    Font(R.font.koulen, FontWeight.Normal),
    Font(R.font.koulen, FontWeight.Medium),
    Font(R.font.koulen, FontWeight.SemiBold),
    Font(R.font.koulen, FontWeight.Bold)
)

val DangrekFontFamily = FontFamily(
    Font(R.font.dangrek, FontWeight.Normal),
    Font(R.font.dangrek, FontWeight.Medium),
    Font(R.font.dangrek, FontWeight.SemiBold),
    Font(R.font.dangrek, FontWeight.Bold)
)

enum class KhmerFontOption(
    val id: String,
    val displayName: String,
    val khmerName: String,
    val styleNote: String,
    val lineHeightMultiplier: Float
) {
    KANTUMRUY_PRO(
        id = "kantumruy_pro",
        displayName = "Kantumruy Pro",
        khmerName = "កន្ទ្រុមរុយ ប្រូ",
        styleNote = "Clean modern sans",
        lineHeightMultiplier = 1.64f
    ),
    NOTO_SANS_KHMER(
        id = "noto_sans_khmer",
        displayName = "Noto Sans Khmer",
        khmerName = "ណូតូ សាន ខ្មែរ",
        styleNote = "Crisp readable studio",
        lineHeightMultiplier = 1.66f
    ),
    KOULEN(
        id = "koulen",
        displayName = "Koulen",
        khmerName = "គូលែន",
        styleNote = "Bold expressive poster",
        lineHeightMultiplier = 1.72f
    ),
    DANGREK(
        id = "dangrek",
        displayName = "Dangrek",
        khmerName = "ដងរែក",
        styleNote = "Rounded title display",
        lineHeightMultiplier = 1.70f
    );

    fun fontFamily(): FontFamily = when (this) {
        KANTUMRUY_PRO -> KantumruyProFontFamily
        NOTO_SANS_KHMER -> NotoSansKhmerFontFamily
        KOULEN -> KoulenFontFamily
        DANGREK -> DangrekFontFamily
    }

    companion object {
        fun fromId(raw: String?): KhmerFontOption =
            entries.firstOrNull { it.id == raw } ?: KANTUMRUY_PRO
    }
}

/**
 * Returns true if the text contains any Khmer Unicode characters (\u1780..\u17FF or Khmer Symbols \u19E0..\u19FF).
 */
fun containsKhmerScript(text: String): Boolean {
    for (ch in text) {
        val code = ch.code
        if ((code in 0x1780..0x17FF) || (code in 0x19E0..0x19FF)) return true
    }
    return false
}

/**
 * Creates a vertically generous Khmer-safe TextStyle so subscripts (ជើងអក្សរ)
 * and upper diacritics never clip vertically in Compose Text layouts.
 */
fun khmerSafeTextStyle(
    fontOption: KhmerFontOption,
    fontSize: TextUnit,
    fontWeight: FontWeight = FontWeight.Medium,
    isTitle: Boolean = false
): TextStyle {
    val family = if (isTitle) DangrekFontFamily else fontOption.fontFamily()
    val multiplier = if (isTitle) 1.56f else fontOption.lineHeightMultiplier
    return TextStyle(
        fontFamily = family,
        fontWeight = fontWeight,
        fontSize = fontSize,
        lineHeight = (fontSize.value * multiplier).sp,
        letterSpacing = 0.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = true),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None
        )
    )
}

/**
 * Resolves a track title TextStyle that automatically uses Dangrek with generous line height
 * whenever the song title contains Khmer script, and Fraunces otherwise.
 */
fun titleStyleForText(text: String, base: TextStyle): TextStyle {
    return if (containsKhmerScript(text)) {
        base.copy(
            fontFamily = DangrekFontFamily,
            lineHeight = (base.fontSize.value * 1.54f).sp,
            letterSpacing = 0.sp,
            platformStyle = PlatformTextStyle(includeFontPadding = true),
            lineHeightStyle = LineHeightStyle(
                alignment = LineHeightStyle.Alignment.Center,
                trim = LineHeightStyle.Trim.None
            )
        )
    } else {
        base
    }
}

val TewwTypography = Typography(
    // 40px Fraunces bold with tight letter-spacing for big screen titles
    displaySmall = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-1.2).sp
    ),
    // 28px Fraunces bold for Full Player track titles
    headlineLarge = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.6).sp
    ),
    // 26px Fraunces bold for empty-state headings
    headlineMedium = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.5).sp
    ),
    // 22px Fraunces bold for Jump back in / sheet titles
    titleLarge = TextStyle(
        fontFamily = FrauncesFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.4).sp
    ),
    // Inter SemiBold for row and card headers
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    // 15px Inter body
    bodyLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp
    ),
    // 13px Inter captions & subtitles
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp
    ),
    // Pill buttons
    labelLarge = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    // Segmented controls, chips, nav labels
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 17.sp
    ),
    // Uppercase section eyebrows ("OTHER WAYS TO ADD")
    labelSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 1.1.sp
    )
)
