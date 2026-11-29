package com.pantrypulse.app.domain

/**
 * Picks likely product names out of text read from a pack. The brand and product name are usually the
 * biggest print, so lines are ranked by how tall their letters are; dates, prices, weights, ingredients,
 * addresses, phone numbers and web links are filtered out.
 */
object NameTextParser {
    /** [size] is the line's letter height relative to the tallest line in the same frame (0..1). */
    data class Candidate(val text: String, val size: Float, val top: Int)

    private val noiseWords = Regex(
        """\b(exp|expiry|expires|mfg|mfd|manufactured|best\s*before|use\s*by|batch|lot|mrp|rs|inr|price|net\s*(wt|weight|qty|quantity|content)|""" +
            """ingredients?|directions?|storage|store|keep|warning|nutrition|serving|per\s*100|calories|kcal|barcode|fssai|lic|customer\s*care|""" +
            """toll\s*free|made\s+in|marketed|packed|inclusive|taxes|date|veg|vegetarian)\b""",
        RegexOption.IGNORE_CASE,
    )
    private val linkOrContact = Regex("""(www\.|https?:|\.com|\.in\b|@)""", RegexOption.IGNORE_CASE)

    /** The cleaned-up name for one line of text, or null if it doesn't look like a product name. */
    fun accept(raw: String): String? {
        val text = raw.replace(Regex("""\s+"""), " ").trim()
            .replace(Regex("""^[^\p{L}\p{N}]+"""), "")
            .replace(Regex("""[^\p{L}\p{N}%)]+$"""), "")
        if (text.length !in 3..50) return null
        val letters = text.count { it.isLetter() }
        val digits = text.count { it.isDigit() }
        if (letters < 3 || letters.toFloat() / text.length < 0.6f || digits >= 7) return null
        if (noiseWords.containsMatchIn(text) || linkOrContact.containsMatchIn(text)) return null
        return if (text.none { it.isLowerCase() }) titleCase(text) else text
    }

    private fun titleCase(text: String) =
        text.lowercase().split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }

    /** Candidates from one frame, biggest print first. */
    fun candidates(lines: List<OcrLine>): List<Candidate> {
        val tallest = lines.maxOfOrNull { it.height } ?: return emptyList()
        return lines.mapNotNull { l ->
            val text = accept(l.text) ?: return@mapNotNull null
            Candidate(text, l.height.toFloat() / tallest, l.top)
        }.distinctBy { it.text.lowercase() }.sortedByDescending { it.size }
    }
}
