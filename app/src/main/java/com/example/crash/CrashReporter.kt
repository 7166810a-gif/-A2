package com.example.crash

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.system.exitProcess

@Serializable
data class CrashRecord(
    val id: Long,
    val timestampMs: Long,
    val threadName: String,
    val exceptionType: String,
    val message: String,
    val stackTrace: String,
    val deviceInfo: String,
    val isFatal: Boolean,
    val sourceTag: String = "Uncaught"
) {
    fun formatFullReport(): String {
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(timestampMs))
        return buildString {
            appendLine("=== Rhythm Crash & Diagnostics Report ===")
            appendLine("Time: $dateStr")
            appendLine("Severity: ${if (isFatal) "FATAL" else "NON-FATAL ($sourceTag)"}")
            appendLine("Device: $deviceInfo")
            appendLine("Thread: $threadName")
            appendLine("Exception: $exceptionType: $message")
            appendLine("--- Stack Trace ---")
            appendLine(stackTrace)
        }
    }

    fun hebrewHint(): String {
        val combined = "$exceptionType $message".lowercase()
        return when {
            "outofmemory" in combined -> "חריגת זיכרון (למשל עטיפת אלבום גדולה מדי או קובץ שמע פגום)."
            "securityexception" in combined || "permission" in combined -> "חסרה הרשאת גישה לקובץ שמע במכשיר."
            "mediacodec" in combined || "extractor" in combined || "exoplayer" in combined -> "שגיאה בפענוח קובץ שמע ספציפי (קובץ פגום או פורמט לא נתמך)."
            "sqlite" in combined || "room" in combined -> "שגיאת גישה למסד הנתונים המקומי."
            else -> "אירעה שגיאה בלתי צפויה באפליקציה. הנתונים והספרייה שלך שמורים."
        }
    }
}

object CrashReporter {
    private const val PREFS_NAME = "rhythm_crash_logs"
    private const val KEY_LOGS = "crash_records_json"
    private const val MAX_RECORDS = 25

    private val json = Json { ignoreUnknownKeys = true }
    private val _records = MutableStateFlow<List<CrashRecord>>(emptyList())
    val records: StateFlow<List<CrashRecord>> = _records.asStateFlow()

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var installed = false

    fun install(context: Context) {
        appContext = context.applicationContext
        loadFromPrefs(context.applicationContext)
        if (installed) return
        installed = true

        val previousHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            // Prevent crash loop inside CrashActivity itself
            val stackStr = stackTraceToString(throwable)
            if (stackStr.contains("com.example.crash.CrashActivity")) {
                previousHandler?.uncaughtException(thread, throwable)
                return@setDefaultUncaughtExceptionHandler
            }

            val record = buildRecord(
                threadName = thread.name,
                throwable = throwable,
                isFatal = true,
                sourceTag = "UncaughtException"
            )
            persistRecordSynchronously(context.applicationContext, record)

            val launchCrash = Intent(context.applicationContext, CrashActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                putExtra(CrashActivity.EXTRA_CRASH_JSON, json.encodeToString(record))
            }
            runCatching { context.applicationContext.startActivity(launchCrash) }

            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    fun recordNonFatal(sourceTag: String, throwable: Throwable) {
        val ctx = appContext ?: return
        val record = buildRecord(
            threadName = Thread.currentThread().name,
            throwable = throwable,
            isFatal = false,
            sourceTag = sourceTag
        )
        persistRecordSynchronously(ctx, record)
    }

    fun createPreviewRecord(): CrashRecord {
        return CrashRecord(
            id = System.currentTimeMillis(),
            timestampMs = System.currentTimeMillis(),
            threadName = "main",
            exceptionType = "IllegalStateException (תצוגה מקדימה)",
            message = "הדמיית מסך התאוששות מקריסה לבדיקת מערכת הדיאגנוסטיקה",
            stackTrace = "java.lang.IllegalStateException: Simulated crash preview\n" +
                "\tat com.example.crash.CrashReporter.createPreviewRecord(CrashReporter.kt)\n" +
                "\tat com.example.ui.screens.CrashDiagnosticsScreen(CrashDiagnosticsScreen.kt)",
            deviceInfo = buildDeviceInfo(),
            isFatal = true,
            sourceTag = "Preview"
        )
    }

    fun clearAllLogs(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_LOGS)
            .apply()
        _records.value = emptyList()
    }

    fun getLatestRecord(context: Context): CrashRecord? {
        loadFromPrefs(context)
        return _records.value.firstOrNull()
    }

    internal fun buildRecord(
        threadName: String,
        throwable: Throwable,
        isFatal: Boolean,
        sourceTag: String
    ): CrashRecord {
        return CrashRecord(
            id = System.currentTimeMillis(),
            timestampMs = System.currentTimeMillis(),
            threadName = threadName,
            exceptionType = throwable::class.java.simpleName.ifBlank { "Throwable" },
            message = throwable.message ?: "ללא הודעת שגיאה",
            stackTrace = stackTraceToString(throwable),
            deviceInfo = buildDeviceInfo(),
            isFatal = isFatal,
            sourceTag = sourceTag
        )
    }

    private fun persistRecordSynchronously(context: Context, record: CrashRecord) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = parseList(prefs.getString(KEY_LOGS, null))
        val updated = (listOf(record) + existing).take(MAX_RECORDS)
        prefs.edit().putString(KEY_LOGS, json.encodeToString(updated)).commit()
        _records.value = updated
    }

    private fun loadFromPrefs(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        _records.value = parseList(prefs.getString(KEY_LOGS, null))
    }

    private fun parseList(raw: String?): List<CrashRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString<List<CrashRecord>>(raw) }.getOrDefault(emptyList())
    }

    private fun stackTraceToString(throwable: Throwable): String {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        return sw.toString().take(8000)
    }

    private fun buildDeviceInfo(): String {
        return "${Build.MANUFACTURER} ${Build.MODEL} | Android ${Build.VERSION.RELEASE} (SDK ${Build.VERSION.SDK_INT})"
    }
}
