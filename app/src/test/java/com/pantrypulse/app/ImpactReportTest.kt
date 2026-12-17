package com.pantrypulse.app

import com.pantrypulse.app.data.community.Impact
import com.pantrypulse.app.data.community.ImpactBucket
import com.pantrypulse.app.data.community.ImpactReport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ImpactReportTest {
    private fun b(items: Int, kg: Double) = ImpactBucket(items, kg, (kg / 0.4).toInt(), Math.round(kg * 100).toInt())

    @Test fun describesTheTrend() {
        assertEquals("no rescues yet", ImpactReport.trend(0, 0))
        assertEquals("first rescues in this period", ImpactReport.trend(3, 0))
        assertEquals("up 50% (from 4)", ImpactReport.trend(6, 4))
        assertEquals("down 20% (from 5)", ImpactReport.trend(4, 5))
        assertEquals("same as the 30 days before (2)", ImpactReport.trend(2, 2))
    }

    @Test fun progressGoalsAreRoundNumbersAboveWhatIsRescued() {
        assertEquals(10, ImpactReport.nextGoalKg(0.0))
        assertEquals(10, ImpactReport.nextGoalKg(9.9))
        assertEquals(25, ImpactReport.nextGoalKg(10.0))
        assertEquals(100, ImpactReport.nextGoalKg(87.5))
        assertEquals(10000, ImpactReport.nextGoalKg(5000.0))
    }

    @Test fun summaryHasTheNumbersAndTheAssumptions() {
        val i = Impact(b(12, 9.6), 20, 4, 7, 80, null, b(8, 6.0), b(4, 3.6), emptyList(), b(0, 0.0), b(0, 0.0), 0.4, 0L, peopleFedDay = 8, valuePerKg = 100.0)
        val text = ImpactReport.summary(i, now = 0L)
        assertTrue(text.contains("Items rescued: 12"))
        assertTrue(text.contains("9.6 kg"))
        assertTrue(text.contains("24 meals"))
        assertTrue(text.contains("Active donors (last 30 days): 4 of 7 ever"))
        assertTrue(text.contains("₹960"))
        assertTrue(text.contains("fed about 8 people for a whole day"))
        assertTrue(text.contains("₹100 per kg"))
        assertTrue(text.contains("80%"))
        assertTrue(text.contains("up 100% (from 4)"))
        assertTrue(text.contains("Estimates"))
    }
}
