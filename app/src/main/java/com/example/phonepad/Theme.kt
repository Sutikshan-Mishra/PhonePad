package com.example.phonepad

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

/** Inter is the closest free match to Apple's SF Pro. Bundled under the SIL Open Font License. */
val Inter = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

/** iOS dark-mode system colors on a true AMOLED black background. */
object Ios {
    val Black = Color(0xFF000000)
    val Cell = Color(0xFF1C1C1E)
    val Cell2 = Color(0xFF2C2C2E)
    val Cell3 = Color(0xFF3A3A3C)
    val Knob = Color(0xFF48484A)
    val Separator = Color(0xFF38383A)
    val Label = Color(0xFFFFFFFF)
    val Label2 = Color(0xFF8E8E93)
    val Label3 = Color(0xFF636366)

    val Blue = Color(0xFF0A84FF)
    val Green = Color(0xFF30D158)
    val Red = Color(0xFFFF453A)
    val Orange = Color(0xFFFF9F0A)
    val Yellow = Color(0xFFFFD60A)
}
