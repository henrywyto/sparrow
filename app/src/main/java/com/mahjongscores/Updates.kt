package com.mahjongscores

import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.mahjongscores.core.saved
import kotlinx.serialization.Serializable
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.concurrent.thread

data class Release(val version: String, val url: String, val size: Long, val sha256: String?)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data object CheckFailed : UpdateState
    data class Found(val release: Release) : UpdateState
    /** [percent] is 100 once the download is with Android to install. */
    data class Installing(val release: Release, val percent: Int) : UpdateState
    data class InstallFailed(val release: Release) : UpdateState
}

@Serializable private class ReleaseJson(val tag_name: String, val assets: List<AssetJson> = emptyList())
@Serializable private class AssetJson(val name: String, val browser_download_url: String, val size: Long, val digest: String? = null)

const val RELEASES = "https://github.com/henrywyto/sparrow/releases"

/** The APK in GitHub's description of a release, or null if it has none. */
fun readRelease(json: String): Release? {
    val r = saved.decodeFromString<ReleaseJson>(json)
    val a = r.assets.firstOrNull { it.name.endsWith(".apk") && it.browser_download_url.startsWith("$RELEASES/download/") } ?: return null
    return Release(r.tag_name.removePrefix("v"), a.browser_download_url, a.size, a.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"))
}

/** Whether version [a] is later than [b], comparing "1.10.0" and "1.9" number by number. */
fun isNewer(a: String, b: String): Boolean {
    fun parts(s: String) = s.split('.').map { p -> p.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    val x = parts(a); val y = parts(b)
    for (i in 0 until maxOf(x.size, y.size)) (x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }).let { if (it != 0) return it > 0 }
    return false
}

/**
 * Updates the app from its GitHub releases. Android itself refuses an APK that isn't signed with the same key.
 * The first update asks for permission. After that Sparrow counts as its own installer, so on Android 12 or
 * later [UpdateJob] can update it while the phone is idle.
 */
object Updates {
    private const val DAY = 24 * 60 * 60 * 1000L
    private const val JOB = 1

    var state by mutableStateOf<UpdateState>(UpdateState.Idle)

    private fun prefs(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)
    fun auto(c: Context) = prefs(c).getBoolean("auto", true)
    fun setAuto(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("auto", on).apply()
        if (on) opened(c) else c.getSystemService(JobScheduler::class.java).cancel(JOB)
    }

    fun version(c: Context): String = c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0"

    /** Called when the app opens: looks for an update at most once a day. */
    fun opened(c: Context) {
        // Debug builds have a different key, so a release could never install over them.
        if (!auto(c) || c.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) return
        if (System.currentTimeMillis() - prefs(c).getLong("checked", 0) !in 0..DAY) check(c, quiet = true)
        val jobs = c.getSystemService(JobScheduler::class.java)
        if (canInstallQuietly(c) && jobs.getPendingJob(JOB) == null) jobs.schedule(
            JobInfo.Builder(JOB, ComponentName(c, UpdateJob::class.java)).setPeriodic(DAY)
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setRequiresDeviceIdle(true).build(),
        )
    }

    /** With [quiet], only a new version is mentioned: not being offline or up to date. */
    fun check(c: Context, quiet: Boolean = false) {
        if (state is UpdateState.Checking || state is UpdateState.Installing) return
        val before = state
        if (!quiet) state = UpdateState.Checking
        thread {
            val result = runCatching { latest(c) }.fold(
                { if (it == null) UpdateState.Latest else UpdateState.Found(it) }, { UpdateState.CheckFailed },
            )
            if (result != UpdateState.CheckFailed) prefs(c).edit().putLong("checked", System.currentTimeMillis()).apply()
            if (!quiet || (result is UpdateState.Found && state == before)) state = result
        }
    }

    /** The newest release, if it's later than this version. */
    fun latest(c: Context): Release? {
        val http = connect("https://api.github.com/repos/henrywyto/sparrow/releases/latest")
        val text = try { http.inputStream.use { it.readBytes() }.decodeToString() } finally { http.disconnect() }
        return readRelease(text)?.takeIf { isNewer(it.version, version(c)) }
    }

    private fun connect(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000; readTimeout = 30_000
        setRequestProperty("User-Agent", "Sparrow")
        if (responseCode != 200) { disconnect(); throw IOException("HTTP $responseCode") }
    }

    fun install(c: Context, r: Release) {
        if (state is UpdateState.Installing) return
        state = UpdateState.Installing(r, 0)
        thread {
            try {
                download(c, r, quiet = false) { state = UpdateState.Installing(r, it) }
            } catch (_: Exception) {
                state = UpdateState.InstallFailed(r)
            }
        }
    }

    fun canInstallQuietly(c: Context) = Build.VERSION.SDK_INT >= 31 &&
        runCatching { c.packageManager.getInstallSourceInfo(c.packageName).installingPackageName }.getOrNull() == c.packageName

    /** Downloads straight into Android's installer, checks the file is complete, then hands it over. */
    fun download(c: Context, r: Release, quiet: Boolean, stopped: () -> Boolean = { false }, onPercent: (Int) -> Unit) {
        val installer = c.packageManager.packageInstaller
        installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } } // left over from earlier tries
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(c.packageName); setSize(r.size)
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                val sha = MessageDigest.getInstance("SHA-256")
                var done = 0L
                val http = connect(r.url)
                try {
                    http.inputStream.use { from ->
                        session.openWrite("sparrow.apk", 0, r.size).use { to ->
                            val buffer = ByteArray(64 * 1024)
                            var shown = 0
                            while (true) {
                                val n = from.read(buffer)
                                if (n < 0) break
                                if (stopped()) throw IOException("Stopped")
                                to.write(buffer, 0, n); sha.update(buffer, 0, n); done += n
                                val percent = (done * 99 / r.size).toInt().coerceAtMost(99)
                                if (percent != shown) { shown = percent; onPercent(percent) }
                            }
                            session.fsync(to)
                        }
                    }
                } finally { http.disconnect() }
                if (done != r.size) throw IOException("Incomplete download")
                if (r.sha256 != null && sha.digest().joinToString("") { "%02x".format(it) } != r.sha256.lowercase()) throw IOException("Damaged download")
                if (stopped()) throw IOException("Stopped")
                onPercent(100)
                val result = Intent(c, InstallReceiver::class.java).putExtra("quiet", quiet)
                    .putExtra("version", r.version).putExtra("url", r.url).putExtra("size", r.size).putExtra("sha256", r.sha256)
                // Android fills in the result, so this has to be mutable. It only ever goes to our own receiver.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
                session.commit(PendingIntent.getBroadcast(c, id, result, flags).intentSender)
            }
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            throw e
        }
    }
}

/** Hears from Android how an install is going. After a successful one, the new version has already replaced this. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val r = Release(i.getStringExtra("version") ?: return, i.getStringExtra("url") ?: return, i.getLongExtra("size", 0), i.getStringExtra("sha256"))
        val quiet = i.getBooleanExtra("quiet", false)
        when (i.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_SUCCESS -> Updates.state = UpdateState.Idle
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                Updates.state = UpdateState.Found(r)
                if (quiet) runCatching { c.packageManager.packageInstaller.abandonSession(i.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)) }
                else {
                    @Suppress("DEPRECATION") val ask = i.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                    if (ask == null || runCatching { c.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isFailure) Updates.state = UpdateState.InstallFailed(r)
                }
            }
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updates.state = UpdateState.Found(r) // they said no, or we gave up quietly
            else -> Updates.state = if (quiet) UpdateState.Found(r) else UpdateState.InstallFailed(r)
        }
    }
}

/** Updates the app overnight, on Wi-Fi, while nobody is using the phone. */
class UpdateJob : JobService() {
    @Volatile private var stopped = false
    override fun onStartJob(p: JobParameters): Boolean {
        if (!Updates.auto(this) || !Updates.canInstallQuietly(this) || Updates.state is UpdateState.Installing) return false
        thread {
            runCatching { Updates.latest(this)?.let { r -> Updates.download(this, r, quiet = true, { stopped }) {} } }
            if (!stopped) jobFinished(p, false)
        }
        return true
    }
    override fun onStopJob(p: JobParameters): Boolean { stopped = true; return false }
}
