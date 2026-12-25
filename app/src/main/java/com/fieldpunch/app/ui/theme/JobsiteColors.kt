package com.fieldpunch.app.ui.theme

import androidx.compose.ui.graphics.Color
import com.fieldpunch.app.data.model.PunchStatus

object JobsiteColors {
    val Canvas = Color(0xFF111317)
    val Card = Color(0xFF1B1F26)
    val Input = Color(0xFF15181F)
    val Hairline = Color(0xFF2A303C)
    val SafetyOrange = Color(0xFFF97316)
    val SafetyOrangePressed = Color(0xFFEA580C)
    val SafetyOrangeContainer = Color(0x33F97316)
    val OnAccent = Color(0xFFFFFFFF)
    val OnCanvas = Color(0xFFFFFFFF)
    val Muted = Color(0xFF9CA3AF)
    val Draft = Color(0xFF6B7280)
    val Open = Color(0xFFEF4444)
    val InProgress = Color(0xFF3B82F6)
    val Closed = Color(0xFF22C55E)

    const val CanvasArgb: Int = 0xFF111317.toInt()
    const val CardArgb: Int = 0xFF1B1F26.toInt()
    const val InputArgb: Int = 0xFF15181F.toInt()
    const val HairlineArgb: Int = 0xFF2A303C.toInt()
    const val SafetyOrangeArgb: Int = 0xFFF97316.toInt()
    const val SafetyOrangePressedArgb: Int = 0xFFEA580C.toInt()
    const val DraftArgb: Int = 0xFF6B7280.toInt()
    const val OpenArgb: Int = 0xFFEF4444.toInt()
    const val InProgressArgb: Int = 0xFF3B82F6.toInt()
    const val ClosedArgb: Int = 0xFF22C55E.toInt()

    fun status(status: PunchStatus): Color = when (status) {
        PunchStatus.DRAFT -> Draft
        PunchStatus.OPEN -> Open
        PunchStatus.IN_PROGRESS -> InProgress
        PunchStatus.CLOSED -> Closed
    }

    fun statusArgb(status: PunchStatus): Int = when (status) {
        PunchStatus.DRAFT -> DraftArgb
        PunchStatus.OPEN -> OpenArgb
        PunchStatus.IN_PROGRESS -> InProgressArgb
        PunchStatus.CLOSED -> ClosedArgb
    }
}
