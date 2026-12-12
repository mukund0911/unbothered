package app.unbothered

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import app.unbothered.core.Ftc
import app.unbothered.core.FtcHit
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.ZoneId
import java.util.concurrent.TimeUnit

/**
 * The last 30 days of FTC Do Not Call complaints, kept on the phone. Downloaded once a day;
 * lookups never touch the network, so nothing about your calls leaves the phone.
 */
object FtcList {
    private const val DAYS = 30
    private const val WORK = "ftc-update"
    private const val KEY_COUNT = "ftc_count"
    private const val KEY_UPDATED = "ftc_updated"
    private const val KEY_ERROR = "ftc_error"

    @Volatile private var cached: Ftc.Index? = null

    private fun dir(c: Context) = File(c.filesDir, "ftc").apply { mkdirs() }
    private fun indexFile(c: Context) = File(dir(c), "index.bin")

    fun lookup(c: Context, number: Long?): FtcHit? {
        if (number == null) return null
        val index = cached ?: synchronized(this) {
            cached ?: indexFile(c).takeIf { it.exists() }?.inputStream()?.use { Ftc.Index.read(it) }?.also { cached = it }
        }
        return index?.lookup(number)
    }

    data class Status(val numbers: Int, val updated: Long, val error: String)

    fun status(c: Context): Status {
        val p = Store.prefs(c)
        return Status(p.getInt(KEY_COUNT, 0), p.getLong(KEY_UPDATED, 0L), p.getString(KEY_ERROR, "") ?: "")
    }

    /** Daily refresh on any network, plus one right away. */
    fun schedule(c: Context) {
        val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        val wm = WorkManager.getInstance(c)
        wm.enqueueUniquePeriodicWork(
            WORK, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<UpdateWorker>(1, TimeUnit.DAYS).setConstraints(net).build(),
        )
        wm.enqueueUniqueWork(
            "$WORK-now", ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(net).build(),
        )
    }

    fun updateNow(c: Context) {
        val net = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()
        WorkManager.getInstance(c).enqueueUniqueWork(
            "$WORK-now", ExistingWorkPolicy.REPLACE,
            OneTimeWorkRequestBuilder<UpdateWorker>().setConstraints(net).build(),
        )
    }

    /** Downloads missing days, drops days older than 30, rebuilds the index. */
    fun update(c: Context) {
        val today = LocalDate.now(ZoneId.of("America/New_York"))
        val wanted = Ftc.recentWeekdays(today, DAYS)
        val d = dir(c)
        val keep = wanted.map { "$it.bin" }.toSet() + wanted.map { "$it.none" }.toSet() + "index.bin"
        d.listFiles()?.filter { it.name !in keep }?.forEach { it.delete() }

        var failures = 0
        var lastError = ""
        for (day in wanted) {
            val bin = File(d, "$day.bin")
            val none = File(d, "$day.none")
            if (bin.exists() || none.exists()) continue
            try {
                val conn = URL(Ftc.url(day)).openConnection() as HttpURLConnection
                conn.connectTimeout = 20_000
                conn.readTimeout = 60_000
                conn.setRequestProperty("User-Agent", "Unbothered/0.2 (Android call screener)")
                when (val code = conn.responseCode) {
                    200 -> {
                        val reports = conn.inputStream.use { Ftc.parse(it) }
                        val tmp = File(d, "$day.tmp")
                        tmp.outputStream().use { Ftc.writeDay(reports, it) }
                        tmp.renameTo(bin)
                    }
                    404 -> {
                        // Today's file appears around noon Eastern; holidays have none.
                        if (day.isBefore(today.minusDays(1))) none.createNewFile()
                    }
                    else -> { failures++; lastError = "HTTP $code" }
                }
                conn.disconnect()
            } catch (e: Exception) {
                failures++
                lastError = e.javaClass.simpleName + (e.message?.let { ": $it" } ?: "")
            }
        }

        val days = d.listFiles().orEmpty()
            .filter { f -> f.name.endsWith(".bin") && f.name != "index.bin" }
            .map { f -> f.inputStream().use { Ftc.readDay(it) } }
        val index = Ftc.buildIndex(days)
        val tmp = File(d, "index.tmp")
        tmp.outputStream().use { index.write(it) }
        tmp.renameTo(indexFile(c))
        cached = index

        Store.prefs(c).edit()
            .putInt(KEY_COUNT, index.size)
            .putLong(KEY_UPDATED, System.currentTimeMillis())
            .putString(KEY_ERROR, if (failures > 0) lastError else "")
            .apply()
        if (failures > 0 && days.isEmpty()) throw IllegalStateException(lastError)
    }

    class UpdateWorker(context: Context, params: WorkerParameters) : Worker(context, params) {
        override fun doWork(): Result = try {
            update(applicationContext)
            Result.success()
        } catch (e: Exception) {
            if (runAttemptCount < 3) Result.retry() else Result.failure()
        }
    }
}
