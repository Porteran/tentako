package io.github.professorengineergit.tentako

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri

/**
 * Opens a page in the user's browser, never in this app again: without naming the browser,
 * a user who lets Tentako open github.com links would be sent straight back here.
 */
fun openInBrowser(context: Context, url: String) {
    val uri = url.toUri()
    if (uri.scheme != "https" && uri.scheme != "http") return
    // Ask for browsers with a neutral URL, so this app is never among the answers.
    val probe = Intent(Intent.ACTION_VIEW, "https://example.com".toUri()).addCategory(Intent.CATEGORY_BROWSABLE)
    val browsers = context.packageManager.queryIntentActivities(probe, PackageManager.MATCH_ALL)
        .map { it.activityInfo.packageName }
        .filter { it != context.packageName }
    val preferred = context.packageManager.resolveActivity(probe, 0)?.activityInfo?.packageName
    val browser = CustomTabsClient.getPackageName(context, browsers)
        ?: preferred?.takeIf { it in browsers }
        ?: browsers.firstOrNull()
        ?: return
    val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
    tab.intent.setPackage(browser)
    try {
        tab.launchUrl(context, uri)
    } catch (_: ActivityNotFoundException) {
        // No browser installed: nothing sensible to open.
    }
}
