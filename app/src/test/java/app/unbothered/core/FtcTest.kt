package app.unbothered.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FtcTest {
    // Shape copied from the real file (DNC_Complaint_Numbers_2026-12-09.csv).
    private val csv = """
        Company_Phone_Number,Created_Date,Violation_Date,Consumer_City,Consumer_State,Consumer_Area_Code,Subject,Recorded_Message_Or_Robocall
        4064142094,2026-12-08 00:01:06,2026-12-04 17:48:00,Billings,Montana,406,Other,Y
        3218661469,2026-12-08 00:11:22,2026-12-07 18:34:00,Cambridge,Massachusetts,508,"Reducing your debt (credit cards, mortgage, student loans)",Y
        9016403727,2026-12-08 00:37:46,2026-12-07 13:44:00,Memphis,Tennessee,901,"Calls pretending to be government, businesses, or family and friends",N
        4064142094,2026-12-08 01:00:00,2026-12-07 10:00:00,Helena,Montana,406,Other,N
    """.trimIndent()

    private fun parse(text: String) = Ftc.parse(ByteArrayInputStream(text.toByteArray()))

    @Test fun parsesQuotedSubjects() {
        val cols = Ftc.splitCsv("1,2,\"a, b\",\"say \"\"hi\"\"\",Y")
        assertEquals(listOf("1", "2", "a, b", "say \"hi\"", "Y"), cols)
    }

    @Test fun indexCountsAndFlags() {
        val index = Ftc.buildIndex(listOf(parse(csv)))
        assertEquals(3, index.size)

        val debt = index.lookup(3218661469L)!!
        assertTrue(debt.debt)
        assertTrue(debt.robocall)
        assertEquals(1, debt.reports)

        val twice = index.lookup(4064142094L)!!
        assertEquals(2, twice.reports)
        assertFalse(twice.debt)
        assertTrue(twice.robocall)

        val imposter = index.lookup(9016403727L)!!
        assertFalse(imposter.debt)
        assertFalse(imposter.robocall)

        assertNull(index.lookup(2065550182L))
        assertNull(index.lookup(null))
    }

    @Test fun mergesDays() {
        val index = Ftc.buildIndex(listOf(parse(csv), parse(csv)))
        assertEquals(4, index.lookup(4064142094L)!!.reports)
    }

    @Test fun indexRoundTrips() {
        val index = Ftc.buildIndex(listOf(parse(csv)))
        val bytes = ByteArrayOutputStream().also { index.write(it) }.toByteArray()
        val back = Ftc.Index.read(ByteArrayInputStream(bytes))
        assertEquals(index.size, back.size)
        assertTrue(back.lookup(3218661469L)!!.debt)
    }

    @Test fun dayFilesRoundTrip() {
        val day = parse(csv)
        val bytes = ByteArrayOutputStream().also { Ftc.writeDay(day, it) }.toByteArray()
        assertEquals(day.toList(), Ftc.readDay(ByteArrayInputStream(bytes)).toList())
    }

    @Test fun skipsWeekends() {
        val days = Ftc.recentWeekdays(LocalDate.of(2026, 12, 14), 7) // a Monday
        assertEquals(5, days.size)
        assertEquals(LocalDate.of(2026, 12, 14), days.first())
        assertTrue(days.none { it.dayOfWeek.value >= 6 })
    }

    @Test fun urlPattern() = assertEquals(
        "https://www.ftc.gov/sites/default/files/DNC_Complaint_Numbers_2026-12-09.csv",
        Ftc.url(LocalDate.of(2026, 12, 9)),
    )
}
