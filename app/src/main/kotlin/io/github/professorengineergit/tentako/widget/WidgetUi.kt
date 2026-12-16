package io.github.professorengineergit.tentako.widget

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.material3.ColorProviders
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import io.github.professorengineergit.tentako.MainActivity
import io.github.professorengineergit.tentako.R

/** Wallpaper colours where Android has them, GitHub's neutral colours before Android 12. */
@Composable
internal fun WidgetTheme(content: @Composable () -> Unit) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) GlanceTheme(content = content)
    else GlanceTheme(colors = fallbackColors, content = content)
}

private val fallbackColors = ColorProviders(
    light = lightColorScheme(
        primary = Color(0xFF0969DA), onPrimary = Color.White, primaryContainer = Color(0xFFDDF4FF),
        onPrimaryContainer = Color(0xFF0A3069), secondaryContainer = Color(0xFFEAEEF2),
        surface = Color.White, onSurface = Color(0xFF1F2328), onSurfaceVariant = Color(0xFF59636E),
        surfaceVariant = Color(0xFFF6F8FA), background = Color.White,
    ),
    dark = darkColorScheme(
        primary = Color(0xFF4493F8), onPrimary = Color(0xFF051D4D), primaryContainer = Color(0xFF0C2D6B),
        onPrimaryContainer = Color(0xFFCAE8FF), secondaryContainer = Color(0xFF262C36),
        surface = Color(0xFF151B23), onSurface = Color(0xFFF0F6FC), onSurfaceVariant = Color(0xFF9198A1),
        surfaceVariant = Color(0xFF212830), background = Color(0xFF0D1117),
    ),
)

/** The widget's rounded background, with the system's corner radius from Android 12 on. */
@Composable
internal fun WidgetSurface(
    onClick: Action?,
    modifier: GlanceModifier = GlanceModifier,
    padding: Int = 16,
    content: @Composable ColumnScope.() -> Unit,
) {
    var base = GlanceModifier.fillMaxSize().appWidgetBackground()
    base = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        base.background(GlanceTheme.colors.widgetBackground).cornerRadius(android.R.dimen.system_app_widget_background_radius)
    } else {
        base.background(ImageProvider(R.drawable.widget_background), colorFilter = ColorFilter.tint(GlanceTheme.colors.widgetBackground))
    }
    if (onClick != null) base = base.clickable(onClick)
    Column(base.then(modifier).padding(padding.dp), content = content)
}

internal object WidgetText {
    @Composable fun title() = TextStyle(GlanceTheme.colors.onSurface, 15.sp, FontWeight.Medium)
    @Composable fun body() = TextStyle(GlanceTheme.colors.onSurface, 14.sp)
    @Composable fun label() = TextStyle(GlanceTheme.colors.onSurface, 13.sp, FontWeight.Medium)
    @Composable fun meta() = TextStyle(GlanceTheme.colors.onSurfaceVariant, 12.sp)
    @Composable fun small() = TextStyle(GlanceTheme.colors.onSurfaceVariant, 11.sp)
}

/** "Updated 2 h ago" when what is shown is a saved copy. Shows nothing for fresh data. */
@Composable
internal fun UpdatedLine(fetchedAt: Long?, stale: Boolean, modifier: GlanceModifier = GlanceModifier) {
    val text = updatedText(LocalContext.current, fetchedAt, stale) ?: return
    Text(text, modifier, WidgetText.small(), maxLines = 1)
}

/** Data counts as old when GitHub could not be asked, or when the last refresh is long ago. */
internal fun updatedText(context: Context, fetchedAt: Long?, stale: Boolean): String? {
    if (fetchedAt == null || fetchedAt <= 0) return null
    val age = System.currentTimeMillis() - fetchedAt
    if (!stale && age < OLD_AFTER) return null
    val minutes = (age / 60_000).coerceAtLeast(1)
    return when {
        minutes < 60 -> context.getString(R.string.widget_updated_minutes, minutes)
        minutes < 48 * 60 -> context.getString(R.string.widget_updated_hours, minutes / 60)
        else -> context.getString(R.string.widget_updated_days, minutes / (24 * 60))
    }
}

/** Hourly refreshes, so anything older than this missed at least two of them. */
private const val OLD_AFTER = 150 * 60_000L

/** A friendly message in place of content: signed out, nothing yet, all done. */
@Composable
internal fun Message(title: String, text: String?, icon: Int?, modifier: GlanceModifier = GlanceModifier) {
    Column(modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) {
            Image(ImageProvider(icon), null, GlanceModifier.size(28.dp), colorFilter = ColorFilter.tint(GlanceTheme.colors.primary))
            Spacer(GlanceModifier.height(8.dp))
        }
        Text(title, style = WidgetText.title().copy(textAlign = TextAlign.Center), maxLines = 2)
        if (text != null) {
            Spacer(GlanceModifier.height(2.dp))
            Text(text, style = WidgetText.meta().copy(textAlign = TextAlign.Center), maxLines = 3)
        }
    }
}

@Composable
internal fun SignedOut() {
    val context = LocalContext.current
    Message(context.getString(R.string.widget_sign_in), context.getString(R.string.widget_sign_in_text), R.drawable.widget_ic_logo)
}

/** Opens the app, or a github.com link in the app, which routes it to a native screen or the web. */
internal fun openApp(context: Context, url: String? = null): Action = actionStartActivity(openIntent(context, url))

internal fun openIntent(context: Context, url: String?): Intent =
    Intent(context, MainActivity::class.java).apply {
        if (url != null) {
            action = Intent.ACTION_VIEW
            data = url.toUri()
        } else {
            action = Intent.ACTION_MAIN
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        setPackage(context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
