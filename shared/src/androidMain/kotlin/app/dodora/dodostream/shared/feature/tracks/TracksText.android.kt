package app.dodora.dodostream.shared.feature.tracks

import java.text.NumberFormat

internal actual fun decimalText(value: Double): String = NumberFormat.getNumberInstance().apply { maximumFractionDigits = 2 }.format(value)
