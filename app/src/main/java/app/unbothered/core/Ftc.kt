package app.unbothered.core

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * The FTC's Do Not Call complaint data: one CSV per weekday at
 * https://www.ftc.gov/sites/default/files/DNC_Complaint_Numbers_YYYY-MM-DD.csv with columns
 * Company_Phone_Number,Created_Date,Violation_Date,Consumer_City,Consumer_State,
 * Consumer_Area_Code,Subject,Recorded_Message_Or_Robocall
 *
 * Each number is packed into one Long: (10-digit number shl 2) or flags, so a month of data
 * (a few hundred thousand reports) fits in a sorted LongArray and lookups are a binary search.
 */
object Ftc {
    const val DEBT = 1L
    const val ROBO = 2L

    fun url(day: LocalDate) = "https://www.ftc.gov/sites/default/files/DNC_Complaint_Numbers_$day.csv"

    /** Weekdays from [days] ago up to today, newest first. The FTC posts no weekend files. */
    fun recentWeekdays(today: LocalDate, days: Int): List<LocalDate> =
        (0 until days).map { today.minusDays(it.toLong()) }
            .filter { it.dayOfWeek != DayOfWeek.SATURDAY && it.dayOfWeek != DayOfWeek.SUNDAY }

    /** Splits one CSV line, honoring double quotes. */
    fun splitCsv(line: String): List<String> {
        val out = ArrayList<String>(8)
        val sb = StringBuilder()
        var quoted = false
        var i = 0
        while (i < line.length) {
            val c = line[i]
            when {
                quoted && c == '"' && i + 1 < line.length && line[i + 1] == '"' -> { sb.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { out.add(sb.toString()); sb.setLength(0) }
                else -> sb.append(c)
            }
            i++
        }
        out.add(sb.toString())
        return out
    }

    /** Parses one day's CSV into packed reports (unsorted, one per complaint). */
    fun parse(input: InputStream): LongArray {
        val out = LongList()
        input.bufferedReader().useLines { lines ->
            var header = true
            var colNumber = 0
            var colSubject = 6
            var colRobo = 7
            for (line in lines) {
                if (line.isBlank()) continue
                val cols = splitCsv(line)
                if (header) {
                    header = false
                    if (cols.firstOrNull()?.contains("Phone", ignoreCase = true) == true) {
                        colNumber = cols.indexOfFirst { it.contains("Phone", true) }.coerceAtLeast(0)
                        colSubject = cols.indexOfFirst { it.equals("Subject", true) }.let { if (it < 0) 6 else it }
                        colRobo = cols.indexOfFirst { it.contains("Robocall", true) }.let { if (it < 0) 7 else it }
                        continue
                    }
                }
                val number = Phone.key(cols.getOrNull(colNumber)) ?: continue
                var flags = 0L
                if (cols.getOrNull(colSubject)?.contains("debt", ignoreCase = true) == true) flags = flags or DEBT
                if (cols.getOrNull(colRobo)?.trim()?.equals("Y", ignoreCase = true) == true) flags = flags or ROBO
                out.add((number shl 2) or flags)
            }
        }
        return out.toArray()
    }

    /** Merges per-day reports into a sorted index: one entry per number, count capped at 255. */
    fun buildIndex(days: List<LongArray>): Index {
        val all = LongArray(days.sumOf { it.size })
        var p = 0
        for (d in days) { d.copyInto(all, p); p += d.size }
        all.sort()
        val numbers = LongList()
        val counts = ArrayList<Byte>()
        val flags = ArrayList<Byte>()
        var i = 0
        while (i < all.size) {
            val n = all[i] shr 2
            var f = 0L
            var c = 0
            while (i < all.size && (all[i] shr 2) == n) { f = f or (all[i] and 3L); c++; i++ }
            numbers.add(n)
            counts.add(minOf(c, 255).toByte())
            flags.add(f.toByte())
        }
        return Index(numbers.toArray(), counts.toByteArray(), flags.toByteArray())
    }

    class Index(val numbers: LongArray, val counts: ByteArray, val flags: ByteArray) {
        val size get() = numbers.size

        fun lookup(number: Long?): FtcHit? {
            if (number == null) return null
            val i = numbers.binarySearch(number)
            if (i < 0) return null
            val f = flags[i].toLong()
            return FtcHit((counts[i].toInt() and 0xFF), debt = f and DEBT != 0L, robocall = f and ROBO != 0L)
        }

        fun write(out: OutputStream) {
            DataOutputStream(out.buffered()).use { d ->
                d.writeInt(numbers.size)
                for (n in numbers) d.writeLong(n)
                d.write(counts)
                d.write(flags)
            }
        }

        companion object {
            fun read(input: InputStream): Index = DataInputStream(input.buffered()).use { d ->
                val n = d.readInt()
                val numbers = LongArray(n) { d.readLong() }
                val counts = ByteArray(n).also { d.readFully(it) }
                val flags = ByteArray(n).also { d.readFully(it) }
                Index(numbers, counts, flags)
            }
        }
    }

    fun writeDay(reports: LongArray, out: OutputStream) =
        DataOutputStream(out.buffered()).use { d -> d.writeInt(reports.size); for (r in reports) d.writeLong(r) }

    fun readDay(input: InputStream): LongArray =
        DataInputStream(input.buffered()).use { d -> LongArray(d.readInt()) { d.readLong() } }

    private class LongList {
        private var a = LongArray(1024)
        private var n = 0
        fun add(v: Long) { if (n == a.size) a = a.copyOf(n * 2); a[n++] = v }
        fun toArray(): LongArray = a.copyOf(n)
    }
}
