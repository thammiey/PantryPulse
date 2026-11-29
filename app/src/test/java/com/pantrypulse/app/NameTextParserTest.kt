package com.pantrypulse.app

import com.pantrypulse.app.domain.NameTextParser
import com.pantrypulse.app.domain.OcrLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NameTextParserTest {
    private fun line(text: String, top: Int, height: Int) = OcrLine(text, 0, top, 300, top + height)

    @Test fun biggestPrintComesFirstAndNoiseIsDropped() {
        val result = NameTextParser.candidates(listOf(
            line("MRP Rs. 120.00", 400, 20),
            line("Himalaya Neem Face Wash", 100, 60),
            line("Net Wt 100 g", 360, 18),
            line("EXP 12/08/26", 380, 18),
            line("Purifying", 170, 30),
            line("www.himalaya.com", 430, 14),
        )).map { it.text }
        assertEquals(listOf("Himalaya Neem Face Wash", "Purifying"), result)
    }

    @Test fun shoutedNamesBecomeTitleCase() {
        assertEquals("Colgate Strong Teeth", NameTextParser.accept("COLGATE STRONG TEETH"))
    }

    @Test fun keepsStrengthsAndTrimsPunctuation() {
        assertEquals("Crocin 500 mg", NameTextParser.accept("  • Crocin 500 mg ™"))
    }

    @Test fun rejectsNumbersTinyAndHugeLines() {
        assertNull(NameTextParser.accept("8901234567890"))
        assertNull(NameTextParser.accept("ab"))
        assertNull(NameTextParser.accept("x".repeat(80)))
        assertNull(NameTextParser.accept("Customer care: 1800 123 4567"))
    }

    @Test fun noLinesNoCandidates() {
        assertEquals(emptyList<NameTextParser.Candidate>(), NameTextParser.candidates(emptyList()))
    }
}
