package com.candlefocus.core.candle

/** The silhouette of a candle. Each one melts in its own way (see [MeltModel]). */
enum class CandleShape {
    /** Wide and sturdy: forms a deep melt pool, few long drips. */
    PILLAR,

    /** Tall and thin: burns down fast, many thin drips. */
    TAPER,

    /** Short and wide, sits in a glass: wax stays inside the glass, no drips. */
    JAR,
}

enum class Rarity { COMMON, RARE, EPIC }

/**
 * A candle the user can light. Colors are ARGB as Long (0xAARRGGBB) so this module
 * stays free of Android classes and can be unit tested on any computer.
 */
data class CandleType(
    val id: String,
    val name: String,
    val description: String,
    val shape: CandleShape,
    /** Main wax color. */
    val wax: Long,
    /** Darker wax for the shaded side of the candle body. */
    val waxShadow: Long,
    /** Color of the liquid wax pool and fresh drips (a little more saturated). */
    val melt: Long,
    /** Hot inner color of the flame (yellow by default). */
    val flameCore: Long = 0xFFFFE7A3,
    /** Outer color of the flame. */
    val flameOuter: Long = 0xFFFF9A2E,
    /** Width compared with a standard pillar (1.0). */
    val widthScale: Float = 1f,
    /** Height compared with a standard pillar (1.0). */
    val heightScale: Float = 1f,
    /** Points needed to unlock it in the collection. 0 = owned from the start. */
    val price: Int = 0,
    val rarity: Rarity = Rarity.COMMON,
    /** Ambient sound that suits it, picked by default when this candle is lit. */
    val ambience: Ambience = Ambience.CRACKLE,
    /** Glass color for [CandleShape.JAR] candles. */
    val glass: Long = 0x55C9D6DF,
)

/** Every candle in the app, in the order the collection shows them. */
object CandleCatalog {
    val all: List<CandleType> = listOf(
        CandleType(
            id = "ivory", name = "Ivory Pillar",
            description = "A plain, honest pillar. Good for any task.",
            shape = CandleShape.PILLAR,
            wax = 0xFFF3EAD8, waxShadow = 0xFFCBBEA3, melt = 0xFFFFF4DC,
        ),
        CandleType(
            id = "beeswax", name = "Honey Beeswax",
            description = "Warm golden wax with a soft honey glow.",
            shape = CandleShape.PILLAR,
            wax = 0xFFE8B04A, waxShadow = 0xFFB07A22, melt = 0xFFF6C860,
            flameCore = 0xFFFFEBB0,
        ),
        CandleType(
            id = "lavender", name = "Lavender Jar",
            description = "Calm purple soy wax in a clear glass jar.",
            shape = CandleShape.JAR,
            wax = 0xFFC9B3E6, waxShadow = 0xFF9A80C0, melt = 0xFFD8C6F0,
            widthScale = 1.25f, heightScale = 0.8f, price = 150, ambience = Ambience.RAIN,
        ),
        CandleType(
            id = "midnight", name = "Midnight Taper",
            description = "Tall, deep blue taper for late study nights.",
            shape = CandleShape.TAPER,
            wax = 0xFF2C3E73, waxShadow = 0xFF18234A, melt = 0xFF3A5196,
            widthScale = 0.55f, heightScale = 1.35f, price = 200, ambience = Ambience.NIGHT,
        ),
        CandleType(
            id = "ember", name = "Ember Red",
            description = "Bold red wax with long, dramatic drips.",
            shape = CandleShape.PILLAR,
            wax = 0xFFB3262E, waxShadow = 0xFF74131A, melt = 0xFFD23A40,
            price = 250,
        ),
        CandleType(
            id = "sage", name = "Sage Garden",
            description = "Soft green wax that smells like a quiet garden.",
            shape = CandleShape.PILLAR,
            wax = 0xFFA9BE96, waxShadow = 0xFF778C66, melt = 0xFFBCD0A8,
            widthScale = 1.1f, heightScale = 0.9f, price = 300, ambience = Ambience.RAIN,
        ),
        CandleType(
            id = "rose", name = "Rose Blush",
            description = "Pale pink taper, light and elegant.",
            shape = CandleShape.TAPER,
            wax = 0xFFF0B9C2, waxShadow = 0xFFC88894, melt = 0xFFF8CCD3,
            widthScale = 0.6f, heightScale = 1.25f, price = 350,
        ),
        CandleType(
            id = "ocean", name = "Ocean Glass",
            description = "Sea-blue wax in a frosted teal jar.",
            shape = CandleShape.JAR,
            wax = 0xFF7FC4D0, waxShadow = 0xFF4D96A3, melt = 0xFF9ADAE4,
            widthScale = 1.25f, heightScale = 0.8f, price = 400, ambience = Ambience.RAIN,
            glass = 0x5577C8C8,
        ),
        CandleType(
            id = "obsidian", name = "Obsidian",
            description = "Black wax with a cool blue-tipped flame.",
            shape = CandleShape.PILLAR,
            wax = 0xFF26242A, waxShadow = 0xFF0E0D10, melt = 0xFF3A3740,
            flameCore = 0xFFE9F4FF, flameOuter = 0xFFFF8A3D,
            price = 600, rarity = Rarity.RARE, ambience = Ambience.NIGHT,
        ),
        CandleType(
            id = "scholar", name = "Golden Scholar",
            description = "Shimmering gold pillar for true focus masters.",
            shape = CandleShape.PILLAR,
            wax = 0xFFD9B45A, waxShadow = 0xFF9C7A2A, melt = 0xFFF0CF78,
            flameCore = 0xFFFFF4C8,
            widthScale = 1.1f, heightScale = 1.1f, price = 1200, rarity = Rarity.EPIC,
        ),
        CandleType(
            id = "aurora", name = "Aurora",
            description = "Layered violet and teal wax with a green-edged flame.",
            shape = CandleShape.TAPER,
            wax = 0xFF6F5BC4, waxShadow = 0xFF3E2F86, melt = 0xFF59C2B4,
            flameCore = 0xFFF2FFE8, flameOuter = 0xFF7BE0A0,
            widthScale = 0.65f, heightScale = 1.3f, price = 2000, rarity = Rarity.EPIC, ambience = Ambience.NIGHT,
        ),
    )

    val starterIds: Set<String> = all.filter { it.price == 0 }.map { it.id }.toSet()

    val default: CandleType = all.first()

    fun byId(id: String?): CandleType = all.firstOrNull { it.id == id } ?: default
}

/** Background sound played while a candle burns. */
enum class Ambience(val label: String) {
    SILENT("Silence"),
    CRACKLE("Crackling wick"),
    RAIN("Soft rain"),
    NIGHT("Night wind"),
}

