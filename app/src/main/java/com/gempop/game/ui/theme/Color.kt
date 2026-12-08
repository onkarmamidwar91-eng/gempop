package com.gempop.game.ui.theme

import androidx.compose.ui.graphics.Color
import com.gempop.game.engine.GemType

val NightIndigo = Color(0xFF120B2E)
val DeepRoyalPurple = Color(0xFF1F1347)
val MidnightCard = Color(0xFF281A5A)
val BoardCellDark = Color(0xFF1A113E)
val BoardCellLight = Color(0xFF241752)
val GoldCoin = Color(0xFFFFC93C)
val GoldDeep = Color(0xFFE08E00)
val MintGlow = Color(0xFF2EE59D)
val CoralAlert = Color(0xFFFF4D6D)
val SkyCrystal = Color(0xFF3CC7FF)
val SoftLavender = Color(0xFFD7CEFF)

val RubyMain = Color(0xFFFF2E5B)
val RubyLight = Color(0xFFFF8AA3)
val RubyDark = Color(0xFFA6002C)

val SapphireMain = Color(0xFF1E88FF)
val SapphireLight = Color(0xFF84C9FF)
val SapphireDark = Color(0xFF0047A8)

val EmeraldMain = Color(0xFF16D47B)
val EmeraldLight = Color(0xFF83F7BC)
val EmeraldDark = Color(0xFF007D42)

val TopazMain = Color(0xFFFFBE1A)
val TopazLight = Color(0xFFFFE585)
val TopazDark = Color(0xFFC47A00)

val AmethystMain = Color(0xFFB338FF)
val AmethystLight = Color(0xFFE09EFF)
val AmethystDark = Color(0xFF6A00B8)

val DiamondMain = Color(0xFFEBF7FF)
val DiamondLight = Color(0xFFFFFFFF)
val DiamondDark = Color(0xFF8AC4E8)

fun GemType.primaryColor(): Color = when (this) {
    GemType.RUBY -> RubyMain
    GemType.SAPPHIRE -> SapphireMain
    GemType.EMERALD -> EmeraldMain
    GemType.TOPAZ -> TopazMain
    GemType.AMETHYST -> AmethystMain
    GemType.DIAMOND -> DiamondMain
}

fun GemType.highlightColor(): Color = when (this) {
    GemType.RUBY -> RubyLight
    GemType.SAPPHIRE -> SapphireLight
    GemType.EMERALD -> EmeraldLight
    GemType.TOPAZ -> TopazLight
    GemType.AMETHYST -> AmethystLight
    GemType.DIAMOND -> DiamondLight
}

fun GemType.shadowColor(): Color = when (this) {
    GemType.RUBY -> RubyDark
    GemType.SAPPHIRE -> SapphireDark
    GemType.EMERALD -> EmeraldDark
    GemType.TOPAZ -> TopazDark
    GemType.AMETHYST -> AmethystDark
    GemType.DIAMOND -> DiamondDark
}
