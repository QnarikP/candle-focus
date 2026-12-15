package com.candlefocus.core.shop

import java.net.URLEncoder

/** A place to buy real candles, shown in the "Buy real candles" tab. */
data class ShopLink(
    val id: String,
    val title: String,
    val subtitle: String,
    val url: String,
)

/**
 * Where to buy real candles. These are plain search links for now, so there is no paid
 * partnership implied. When affiliate programs are approved, put the partner tag in
 * [affiliateTags] (key = link id) and it is added to that link automatically.
 * Keep the "links may earn us a commission" note on screen once any tag is set.
 */
object ShopLinks {
    /** Example: mapOf("amazon" to "tag=yourtag-20"). Empty = no affiliate links. */
    var affiliateTags: Map<String, String> = emptyMap()

    val hasAffiliateLinks: Boolean get() = affiliateTags.isNotEmpty()

    fun links(candleName: String? = null): List<ShopLink> {
        val q = enc(((candleName ?: "") + " candle").trim())
        return listOf(
            ShopLink("nearby", "Candle shops near you", "Opens Maps with stores close by",
                "https://www.google.com/maps/search/?api=1&query=" + enc("candle shop")),
            ShopLink("etsy", "Handmade candles", "Small makers on Etsy",
                "https://www.etsy.com/search?q=" + enc("handmade soy candle")),
            ShopLink("amazon", "Everyday candles", "Pillars, tapers and jars on Amazon",
                "https://www.amazon.com/s?k=$q"),
            ShopLink("ikea", "Simple home candles", "Unscented basics at IKEA",
                "https://www.ikea.com/search/?q=" + enc("candle")),
            ShopLink("search", "Find this candle", "Web search for a candle like the one you burn",
                "https://www.google.com/search?tbm=shop&q=$q"),
        ).map { link ->
            val tag = affiliateTags[link.id]
            if (tag.isNullOrBlank()) link else link.copy(url = link.url + (if ('?' in link.url) "&" else "?") + tag)
        }
    }

    /** Shown under the shop list. Real flames need care. */
    val safetyTips: List<String> = listOf(
        "Never leave a burning candle alone or near sleeping people.",
        "Keep candles 30 cm (1 ft) away from books, curtains and anything that can catch fire.",
        "Trim the wick to about 5 mm before lighting for a calm, clean flame.",
        "Burn pillars until the whole top is liquid (about 1 hour per 2.5 cm width) to avoid tunnelling.",
        "Stop when 1 cm of wax is left, and put candles out with a snuffer, not water.",
    )

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}
