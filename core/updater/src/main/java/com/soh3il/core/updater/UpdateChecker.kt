package com.soh3il.core.updater

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

data class UpdateInfo(
    val hasUpdate: Boolean,
    val latestVersionName: String,
    val changelog: String,
    val releaseHtmlUrl: String
)

/**
 * Reads release metadata from the project's official GitHub page.
 * Installation remains delegated to the platform's trusted distribution channel.
 */
object UpdateChecker {

    private const val GITHUB_REPO = "xSOH3ILx/Gahshomar"
    private const val GITHUB_API_URL = "https://api.github.com/repos/$GITHUB_REPO/releases/latest"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private fun executeAllowed(initial: Request): okhttp3.Response {
        var request = initial
        repeat(5) {
            val response = client.newCall(request).execute()
            if (response.code !in 300..399) return response
            val location = response.header("Location")
            response.close()
            if (location.isNullOrBlank()) {
                throw IOException("پاسخ تغییر مسیر بدون مقصد بود")
            }
            val next = request.url.resolve(location)
                ?: throw IOException("مقصد تغییر مسیر نامعتبر است")
            if (!UpdateUrlPolicy.isAllowed(next.toString())) {
                throw SecurityException("مقصد به‌روزرسانی خارج از GitHub مجاز نیست")
            }
            request = request.newBuilder().url(next).build()
        }
        throw IOException("تغییر مسیر به‌روزرسانی بیش از حد تکرار شد")
    }

    suspend fun checkForUpdates(currentVersionName: String, executeRequest: (Request) -> okhttp3.Response = ::executeAllowed): UpdateInfo = withContext(Dispatchers.IO) {
        check(UpdateUrlPolicy.isAllowed(GITHUB_API_URL))

        val request = Request.Builder()
            .url(GITHUB_API_URL)
            .header("Accept", "application/vnd.github.v3+json")
            .build()

        executeRequest(request).use { response ->
            if (response.code != 200) throw IOException("بررسی نسخه با خطای سرور روبه‌رو شد")
            val body = response.body.string()
            if (body.isBlank()) throw IOException("پاسخ بررسی نسخه خالی بود")
            val json = JSONObject(body)
            val latestVersionName = json.optString("tag_name", "").removePrefix("v")
            if (!latestVersionName.matches(Regex("[0-9]+(?:\\.[0-9]+)*")) ||
                latestVersionName.split('.').any { it.toIntOrNull() == null }) {
                throw IOException("شماره نسخه در پاسخ معتبر نبود")
            }
            val releaseHtmlUrl = json.optString("html_url", "")
            if (!UpdateUrlPolicy.isAllowed(releaseHtmlUrl)) throw IOException("نشانی انتشار معتبر نبود")
            val defaultChangelog = "بهبود پایداری، رفع باگ‌ها و ارتقای رابط کاربری"
            val changelog = if (json.isNull("body")) {
                defaultChangelog
            } else {
                json.optString("body", defaultChangelog)
            }
            UpdateInfo(
                hasUpdate = isVersionNewer(latestVersionName, currentVersionName),
                latestVersionName = latestVersionName,
                changelog = changelog,
                releaseHtmlUrl = releaseHtmlUrl
            )
        }
    }

    private fun isVersionNewer(latest: String, current: String): Boolean {
        val latestParts = latest.split(".").mapNotNull { it.toIntOrNull() }
        val currentParts = current.split(".").mapNotNull { it.toIntOrNull() }
        val size = maxOf(latestParts.size, currentParts.size)
        for (i in 0 until size) {
            val latestPart = latestParts.getOrElse(i) { 0 }
            val currentPart = currentParts.getOrElse(i) { 0 }
            if (latestPart > currentPart) return true
            if (latestPart < currentPart) return false
        }
        return false
    }

    fun openReleasePage(context: Context, url: String): Boolean {
        if (!UpdateUrlPolicy.isAllowed(url)) return false
        return try {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, url.toUri()).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
            true
        } catch (_: android.content.ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }
}
