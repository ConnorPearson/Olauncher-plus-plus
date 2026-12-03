package app.olauncher.helper

import android.content.Context
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Lightweight rolling JSON logger for Olauncher++.
 *
 * Entries are appended to  <filesDir>/ollogs/olauncher.json  as a JSON array.
 * Entries older than RETENTION_DAYS are pruned on each write.
 * All file I/O is dispatched to a single-thread executor so the UI thread is never blocked.
 *
 * Usage:
 *   OlLogger.init(context)          // call once from Application or MainActivity.onCreate
 *   OlLogger.w("tag", "message")
 *   OlLogger.e("tag", "message", optionalThrowable)
 */
object OlLogger {

    const val ENABLED = true
    private const val RETENTION_DAYS = 7L
    private const val LOG_DIR = "ollogs"
    const val LOG_FILE = "olauncher.json"

    private val executor = Executors.newSingleThreadExecutor()
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSSZ", Locale.US)
    private var logFile: File? = null

    fun init(context: Context) {
        if (!ENABLED) return
        val dir = File(context.filesDir, LOG_DIR).also { it.mkdirs() }
        logFile = File(dir, LOG_FILE)
        installUncaughtExceptionHandler()
    }

    fun i(tag: String, msg: String) = append("INFO", tag, msg, null)
    fun w(tag: String, msg: String, t: Throwable? = null) = append("WARN", tag, msg, t)
    fun e(tag: String, msg: String, t: Throwable? = null) = append("ERROR", tag, msg, t)

    private fun append(level: String, tag: String, msg: String, t: Throwable?) {
        if (!ENABLED) return
        val entry = JSONObject().apply {
            put("ts", dateFmt.format(Date()))
            put("level", level)
            put("tag", tag)
            put("msg", msg)
            if (t != null) put("exception", t.stackTraceToString())
        }
        executor.execute { writeEntry(entry) }
    }

    private fun writeEntry(entry: JSONObject) {
        val file = logFile ?: return
        try {
            val cutoff = System.currentTimeMillis() - RETENTION_DAYS * 24 * 60 * 60 * 1000L

            // Load existing entries, pruning anything older than the retention window
            val array = if (file.exists()) {
                try {
                    val existing = JSONArray(file.readText())
                    val pruned = JSONArray()
                    for (i in 0 until existing.length()) {
                        val obj = existing.optJSONObject(i) ?: continue
                        val ts = obj.optString("ts")
                        try {
                            if (dateFmt.parse(ts)?.time ?: 0L >= cutoff) pruned.put(obj)
                        } catch (_: Exception) {
                            pruned.put(obj) // keep entries we can't parse
                        }
                    }
                    pruned
                } catch (_: Exception) {
                    JSONArray() // corrupt file — start fresh
                }
            } else JSONArray()

            array.put(entry)
            file.writeText(array.toString(2))
        } catch (e: Exception) {
            // Swallow — logging must never crash the app
        }
    }

    private fun installUncaughtExceptionHandler() {
        val existing = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            // Write synchronously on the crash thread so we don't lose it
            val entry = JSONObject().apply {
                put("ts", dateFmt.format(Date()))
                put("level", "CRASH")
                put("tag", "UncaughtException")
                put("msg", "Uncaught exception on thread: ${thread.name}")
                put("exception", throwable.stackTraceToString())
                put("device", "${Build.MANUFACTURER} ${Build.MODEL} API ${Build.VERSION.SDK_INT}")
            }
            writeEntry(entry)
            existing?.uncaughtException(thread, throwable)
        }
    }
}
