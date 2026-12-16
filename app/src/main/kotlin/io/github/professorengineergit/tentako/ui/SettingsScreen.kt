package io.github.professorengineergit.tentako.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings as AndroidSettings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.compose.ui.res.pluralStringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.professorengineergit.tentako.BuildConfig
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.Reason
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.DateStyle
import io.github.professorengineergit.tentako.data.Grouping
import io.github.professorengineergit.tentako.data.ImageMode
import io.github.professorengineergit.tentako.data.Palette
import io.github.professorengineergit.tentako.data.RowDensity
import io.github.professorengineergit.tentako.data.Session
import io.github.professorengineergit.tentako.data.Settings
import io.github.professorengineergit.tentako.data.StartTab
import io.github.professorengineergit.tentako.data.SwipeAction
import io.github.professorengineergit.tentako.data.ThemeMode
import io.github.professorengineergit.tentako.data.WebMode
import kotlinx.coroutines.launch

/** Settings are split into short pages by topic, like Android's own settings. */
private enum class Page(val key: String, @StringRes val title: Int, @StringRes val summary: Int) {
    APPEARANCE("appearance", R.string.settings_appearance, R.string.settings_appearance_summary),
    INBOX("inbox", R.string.settings_inbox, R.string.settings_inbox_summary),
    READING("reading", R.string.settings_reading, R.string.settings_reading_summary),
    NOTIFICATIONS("notifications", R.string.settings_notifications, R.string.settings_notifications_summary),
    DATA("data", R.string.settings_data, R.string.settings_data_summary),
    ACCOUNT("account", R.string.settings_account, R.string.settings_account_summary),
    ABOUT("about", R.string.settings_about, R.string.settings_about_summary),
}

private fun Page.icon(): ImageVector = when (this) {
    Page.APPEARANCE -> TentakoIcons.Palette
    Page.INBOX -> TentakoIcons.Inbox
    Page.READING -> TentakoIcons.OpenInNew
    Page.NOTIFICATIONS -> Icons.Outlined.Notifications
    Page.DATA -> TentakoIcons.Storage
    Page.ACCOUNT -> Icons.Outlined.Person
    Page.ABOUT -> Icons.Outlined.Info
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(main: MainViewModel) {
    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.tab_settings)) }) }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(vertical = 8.dp)) {
            Page.entries.forEach { page ->
                item {
                    ListItem(
                        headlineContent = { Text(stringResource(page.title)) },
                        supportingContent = { Text(stringResource(page.summary)) },
                        leadingContent = { Icon(page.icon(), null, tint = MaterialTheme.colorScheme.primary) },
                        modifier = Modifier.clickable { main.navigate(Route.SettingsPage(page.key)) },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsPageScreen(main: MainViewModel, key: String) {
    val page = Page.entries.firstOrNull { it.key == key } ?: Page.APPEARANCE
    val settings by AppGraph.settings.state.collectAsStateWithLifecycle()
    val set: ((Settings) -> Settings) -> Unit = AppGraph.settings::update
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(page.title)) },
                navigationIcon = { IconButton(onClick = { main.back() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.back)) } },
            )
        },
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            when (page) {
                Page.APPEARANCE -> Appearance(settings, set)
                Page.INBOX -> InboxSettings(settings, set)
                Page.READING -> Reading(settings, set)
                Page.NOTIFICATIONS -> Notifications(settings, set)
                Page.DATA -> DataSettings()
                Page.ACCOUNT -> Account(main)
                Page.ABOUT -> About(main)
            }
        }
    }
}

@Composable
private fun Appearance(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    Choice(R.string.set_theme, s.theme, ThemeMode.entries, { stringResource(themeText(it)) }) { v -> set { it.copy(theme = v) } }
    val palettes = Palette.entries.filter { it != Palette.WALLPAPER || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S }
    Choice(R.string.set_palette, s.palette, palettes, { stringResource(paletteText(it)) }) { v -> set { it.copy(palette = v) } }
    Toggle(R.string.set_pure_black, R.string.set_pure_black_summary, s.pureBlack) { v -> set { it.copy(pureBlack = v) } }
    Choice(R.string.set_density, s.density, RowDensity.entries, {
        stringResource(if (it == RowDensity.COMPACT) R.string.density_compact else R.string.density_comfortable)
    }) { v -> set { it.copy(density = v) } }
    Choice(R.string.set_dates, s.dates, DateStyle.entries, { stringResource(dateText(it)) }) { v -> set { it.copy(dates = v) } }
    Choice(R.string.set_start, s.startTab, StartTab.entries, {
        stringResource(if (it == StartTab.WORK) R.string.tab_work else R.string.tab_inbox)
    }) { v -> set { it.copy(startTab = v) } }
}

@Composable
private fun InboxSettings(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    Toggle(R.string.set_show_read, R.string.set_show_read_summary, s.showRead) { v -> set { it.copy(showRead = v) } }
    Choice(R.string.set_grouping, s.grouping, Grouping.entries, { stringResource(groupingText(it)) }) { v -> set { it.copy(grouping = v) } }
    Header(R.string.header_swipe)
    Choice(R.string.set_swipe_right, s.swipeRight, SwipeAction.entries, { stringResource(swipeText(it)) }) { v -> set { it.copy(swipeRight = v) } }
    Choice(R.string.set_swipe_left, s.swipeLeft, SwipeAction.entries, { stringResource(swipeText(it)) }) { v -> set { it.copy(swipeLeft = v) } }
    Header(R.string.header_behaviour)
    Toggle(R.string.set_open_marks_read, null, s.openMarksRead) { v -> set { it.copy(openMarksRead = v) } }
    Choice(R.string.set_undo, s.undoSeconds, listOf(0, 5, 10, 20), {
        if (it == 0) stringResource(R.string.undo_off) else pluralStringResource(R.plurals.seconds, it, it)
    }) { v -> set { it.copy(undoSeconds = v) } }
}

@Composable
private fun Reading(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    Choice(R.string.set_images, s.images, ImageMode.entries, { stringResource(imageText(it)) }) { v -> set { it.copy(images = v) } }
    Text(
        stringResource(R.string.set_images_note), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp),
    )
    Header(R.string.header_links)
    Toggle(R.string.set_links_in_app, R.string.set_links_in_app_summary, s.linksInApp) { v -> set { it.copy(linksInApp = v) } }
    Choice(R.string.set_web, s.web, WebMode.entries, {
        stringResource(if (it == WebMode.BROWSER) R.string.web_browser else R.string.web_in_app)
    }) { v -> set { it.copy(web = v) } }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Action(R.string.set_open_by_default, R.string.set_open_by_default_summary) {
            context.startActivity(
                Intent(AndroidSettings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS, "package:${context.packageName}".toUri()),
            )
        }
    }
}

@Composable
private fun Notifications(s: Settings, set: ((Settings) -> Settings) -> Unit) {
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Snacks.show(Snack(R.string.permission_denied))
    }
    Choice(R.string.set_interval, s.backgroundMinutes, listOf(0, 15, 30, 60, 180), {
        if (it == 0) stringResource(R.string.interval_off) else pluralStringResource(R.plurals.interval_minutes, it, it)
    }) { v ->
        set { it.copy(backgroundMinutes = v) }
        if (v > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    Text(
        stringResource(R.string.set_interval_note), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp),
    )
    Header(R.string.header_notify_about)
    Reason.entries.forEach { reason ->
        Toggle(reasonText(reason), null, reason in s.notifyReasons) { on ->
            set { it.copy(notifyReasons = if (on) it.notifyReasons + reason else it.notifyReasons - reason) }
        }
    }
    Header(R.string.header_behaviour)
    Toggle(R.string.set_unmetered, R.string.set_unmetered_summary, s.onlyUnmetered) { v -> set { it.copy(onlyUnmetered = v) } }
    val hours = (0..23).toList()
    Choice(R.string.set_quiet_from, s.quietFrom, hours, { "%02d:00".format(it) }) { v -> set { it.copy(quietFrom = v) } }
    Choice(R.string.set_quiet_until, s.quietUntil, hours, { "%02d:00".format(it) }) { v -> set { it.copy(quietUntil = v) } }
    Action(R.string.set_system_notifications, R.string.set_system_notifications_summary) {
        context.startActivity(Intent(AndroidSettings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(AndroidSettings.EXTRA_APP_PACKAGE, context.packageName))
    }
}

@Composable
private fun DataSettings() {
    val context = LocalContext.current
    val limits by AppGraph.limits.state.collectAsStateWithLifecycle()
    val outbox by AppGraph.outbox.state.collectAsStateWithLifecycle()
    var size by remember { mutableStateOf(AppGraph.cacheBytes()) }
    var confirmClear by remember { mutableStateOf(false) }
    Action(R.string.set_cache, null, stringResource(R.string.set_cache_summary, Formatter.formatShortFileSize(context, size))) { confirmClear = true }
    Header(R.string.header_pending)
    val failed = outbox.count { it.error != null }
    Info(stringResource(R.string.pending_count, outbox.size - failed, failed))
    if (outbox.isNotEmpty()) Action(R.string.send_now, null) { AppGraph.scope.launch { AppGraph.outbox.flush() } }
    Header(R.string.header_rate_limits)
    if (limits.isEmpty()) Info(stringResource(R.string.rate_unknown))
    limits.values.sortedBy { it.resource }.forEach {
        Info("${it.resource}: " + stringResource(R.string.rate_line, it.remaining, it.limit, clock(context, it.resetAt)))
    }
    Text(
        stringResource(R.string.rate_note), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text(stringResource(R.string.clear_cache_title)) },
            text = { Text(stringResource(R.string.clear_cache_text)) },
            confirmButton = {
                TextButton(onClick = {
                    AppGraph.clearCache()
                    size = AppGraph.cacheBytes()
                    confirmClear = false
                }) { Text(stringResource(R.string.clear)) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun Account(main: MainViewModel) {
    val session by AppGraph.session.state.collectAsStateWithLifecycle()
    var login by remember { mutableStateOf<String?>(null) }
    var confirm by remember { mutableStateOf(false) }
    LaunchedEffect(session) {
        login = if (session == Session.Kind.ACCOUNT) runCatching { AppGraph.api.viewer() }.getOrNull() else null
    }
    Info(
        when (session) {
            Session.Kind.DEMO -> stringResource(R.string.account_demo)
            else -> login?.let { stringResource(R.string.account_signed_in, it) } ?: stringResource(R.string.account_signed_in_unknown)
        },
    )
    Action(if (session == Session.Kind.DEMO) R.string.leave_demo else R.string.sign_out, null) { confirm = true }
    Text(
        stringResource(R.string.account_note), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
    )
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            title = { Text(stringResource(R.string.sign_out_title)) },
            text = { Text(stringResource(R.string.sign_out_text)) },
            confirmButton = { TextButton(onClick = { confirm = false; main.signOut() }) { Text(stringResource(R.string.sign_out)) } },
            dismissButton = { TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun About(main: MainViewModel) {
    Info(stringResource(R.string.about_version, BuildConfig.VERSION_NAME))
    Action(R.string.about_source, null, REPO) { main.webLink = REPO }
    Action(R.string.about_report, R.string.about_report_summary) { main.webLink = "$REPO/issues/new/choose" }
    Action(R.string.about_license, R.string.about_license_summary) { main.webLink = "$REPO/blob/main/LICENSE" }
    Text(
        stringResource(R.string.about_privacy), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(20.dp),
    )
}

private const val REPO = "https://github.com/ProfessorEngineergit/tentako"

// Rows

@Composable
private fun Header(@StringRes text: Int) = SectionHeader(stringResource(text))

@Composable
private fun Info(text: String) = ListItem(headlineContent = { Text(text, style = MaterialTheme.typography.bodyMedium) })

@Composable
private fun Action(@StringRes title: Int, @StringRes summary: Int?, summaryText: String? = null, onClick: () -> Unit) = ListItem(
    headlineContent = { Text(stringResource(title)) },
    supportingContent = (summaryText ?: summary?.let { stringResource(it) })?.let { { Text(it) } },
    modifier = Modifier.clickable(onClick = onClick),
)

@Composable
private fun Toggle(@StringRes title: Int, @StringRes summary: Int?, checked: Boolean, onChange: (Boolean) -> Unit) = ListItem(
    headlineContent = { Text(stringResource(title)) },
    supportingContent = summary?.let { { Text(stringResource(it)) } },
    trailingContent = { Switch(checked = checked, onCheckedChange = null) },
    modifier = Modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
)

/** One row showing the current choice; tapping opens a dialog with all of them. */
@Composable
private fun <T> Choice(@StringRes title: Int, value: T, options: List<T>, label: @Composable (T) -> String, onSelect: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    ListItem(
        headlineContent = { Text(stringResource(title)) },
        supportingContent = { Text(label(value)) },
        modifier = Modifier.clickable { open = true },
    )
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(stringResource(title)) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { option ->
                        Row(
                            Modifier.fillMaxWidth().selectable(selected = option == value, role = Role.RadioButton) {
                                onSelect(option)
                                open = false
                            }.padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = option == value, onClick = null)
                            Text(label(option), modifier = Modifier.padding(start = 12.dp))
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Suppress("unused")
@Composable
private fun CheckRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) = Row(
    Modifier.fillMaxWidth().toggleable(value = checked, role = Role.Checkbox, onValueChange = onChange).padding(horizontal = 20.dp, vertical = 6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Checkbox(checked = checked, onCheckedChange = null)
    Text(text, modifier = Modifier.padding(start = 12.dp))
}

@StringRes private fun themeText(t: ThemeMode) = when (t) {
    ThemeMode.SYSTEM -> R.string.theme_system
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
}

@StringRes private fun paletteText(p: Palette) = when (p) {
    Palette.WALLPAPER -> R.string.palette_wallpaper
    Palette.GITHUB -> R.string.palette_github
    Palette.TENTAKO -> R.string.palette_tentako
}

@StringRes private fun dateText(d: DateStyle) = when (d) {
    DateStyle.RELATIVE -> R.string.dates_relative
    DateStyle.EXACT -> R.string.dates_exact
    DateStyle.BOTH -> R.string.dates_both
}

@StringRes private fun groupingText(g: Grouping) = when (g) {
    Grouping.NEEDS_YOU -> R.string.grouping_needs_you
    Grouping.REPOSITORY -> R.string.grouping_repository
    Grouping.NONE -> R.string.grouping_none
}

@StringRes private fun swipeText(a: SwipeAction) = when (a) {
    SwipeAction.DONE -> R.string.action_done
    SwipeAction.READ -> R.string.action_read
    SwipeAction.SNOOZE -> R.string.action_snooze
    SwipeAction.NONE -> R.string.action_none
}

@StringRes private fun imageText(m: ImageMode) = when (m) {
    ImageMode.ALWAYS -> R.string.images_always
    ImageMode.UNMETERED -> R.string.images_unmetered
    ImageMode.NEVER -> R.string.images_never
}
