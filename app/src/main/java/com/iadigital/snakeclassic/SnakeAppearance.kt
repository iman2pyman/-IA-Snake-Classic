package com.iadigital.snakeclassic

/** Color palettes for optional LCD appearance packs. */
internal object SnakeAppearance {
    data class Theme(
        val name: String,
        val background: Int,
        val snake: Int,
        val wall: Int,
        val pixels: Int
    )

    val THEMES = listOf(
        Theme("NOKIA GREEN", 0xFFB5C98F.toInt(), 0xFF263B2A.toInt(), 0xFF17271B.toInt(), 0xFFA0B97B.toInt()),
        Theme("OCEAN BLUE", 0xFFB8D8E8.toInt(), 0xFF123F68.toInt(), 0xFF082B4A.toInt(), 0xFF83B9D2.toInt()),
        Theme("AMBER GOLD", 0xFFE8D29A.toInt(), 0xFF654018.toInt(), 0xFF40270E.toInt(), 0xFFC9A65E.toInt()),
        Theme("PURPLE NIGHT", 0xFFD2C2E8.toInt(), 0xFF48265F.toInt(), 0xFF2B153D.toInt(), 0xFFAA8ACB.toInt()),
        Theme("RUBY RED", 0xFFE8BDB8.toInt(), 0xFF702522.toInt(), 0xFF451513.toInt(), 0xFFD18A82.toInt())
    )
}
