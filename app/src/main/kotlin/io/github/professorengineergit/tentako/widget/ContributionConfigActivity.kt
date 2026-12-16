package io.github.professorengineergit.tentako.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.FrameLayout
import android.widget.RemoteViews
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.viewinterop.AndroidView
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.core.GitHubLinks
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.Session
import io.github.professorengineergit.tentako.ui.TentakoTheme
import java.text.NumberFormat
import kotlinx.coroutines.launch

/** Set up a contribution graph widget: whose graphs, which period, which colours. */
class ContributionConfigActivity : ComponentActivity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId = intent.extras?.getInt(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Leaving without saving must not leave a half set up widget on the home screen.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            finish()
            return
        }
        WidgetStore.load(this)
        val existing = WidgetStore.config(appWidgetId)
        enableEdgeToEdge()
        setContent {
            val settings by AppGraph.settings.state.collectAsStateWithLifecycle()
            TentakoTheme(settings) {
                ConfigScreen(existing, previewSize(), onSave = ::save, onCancel = ::finish)
            }
        }
    }

    /** The widget's size on the home screen, or a common 4 × 2 before it has one. */
    private fun previewSize(): DpSize? {
        val options = AppWidgetManager.getInstance(this).getAppWidgetOptions(appWidgetId)
        val width = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
        val height = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
        return if (width > 0 && height > 0) DpSize(width.dp, height.dp) else null
    }

    private fun save(config: GraphConfig) {
        val app = applicationContext
        val id = appWidgetId
        AppGraph.scope.launch {
            WidgetStore.saveConfig(id, config)
            ContributionWidget().update(app, GlanceAppWidgetManager(app).getGlanceIdBy(id))
            WidgetSync.refreshSoon(app)
        }
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id))
        finish()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ConfigScreen(existing: GraphConfig?, widgetSize: DpSize?, onSave: (GraphConfig) -> Unit, onCancel: () -> Unit) {
    val context = LocalContext.current
    val start = existing ?: GraphConfig()
    var logins by rememberSaveable { mutableStateOf(start.logins) }
    var weeks by rememberSaveable { mutableIntStateOf(start.weeks) }
    var colors by rememberSaveable { mutableStateOf(start.colors) }
    var showTotal by rememberSaveable { mutableStateOf(start.showTotal) }
    var showLogin by rememberSaveable { mutableStateOf(start.showLogin) }
    val config = GraphConfig(logins, weeks, colors, showTotal, showLogin)
    val kind by AppGraph.session.state.collectAsStateWithLifecycle()
    val snapshot by WidgetStore.snapshot.collectAsStateWithLifecycle()

    // What the preview and the list show for each login; loaded once and shared with the widget.
    val entries = remember { mutableStateMapOf<String, CalendarEntry>() }
    LaunchedEffect(logins, kind) {
        logins.filter { it !in entries }.forEach { login -> entries[login] = WidgetSync.calendar(context, login) }
    }
    val previewSnapshot = if (kind == Session.Kind.ACCOUNT) Snapshot(kind, snapshot.calendars + entries) else snapshot

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.widget_graph_name)) },
                navigationIcon = { IconButton(onClick = onCancel) { Icon(Icons.Default.Close, stringResource(R.string.cancel)) } },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 2.dp) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Button(onClick = { onSave(config) }, enabled = logins.isNotEmpty()) {
                        Text(stringResource(if (existing == null) R.string.widget_config_add else R.string.widget_config_save))
                    }
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).imePadding().verticalScroll(rememberScrollState()),
        ) {
            Preview(config, previewSnapshot, kind, widgetSize)

            Section(stringResource(R.string.widget_config_people))
            if (kind == Session.Kind.SIGNED_OUT) {
                Text(
                    stringResource(R.string.widget_config_signed_out),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            logins.forEach { login ->
                LoginRow(login, entries[login], canRemove = logins.size > 1, onRemove = { logins = logins - login })
            }
            if (logins.size < GraphConfig.MAX_LOGINS) {
                AddLogin(logins, onAdd = { logins = logins + it })
            }

            Section(stringResource(R.string.widget_config_period))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                GraphConfig.PERIODS.forEachIndexed { index, period ->
                    SegmentedButton(
                        selected = weeks == period,
                        onClick = { weeks = period },
                        shape = SegmentedButtonDefaults.itemShape(index, GraphConfig.PERIODS.size),
                    ) {
                        Text(if (period >= 52) stringResource(R.string.widget_period_year) else pluralStringResource(R.plurals.widget_period_weeks, period, period))
                    }
                }
            }
            Text(
                stringResource(R.string.widget_config_period_note),
                Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Section(stringResource(R.string.widget_config_colors))
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GraphColors.entries.forEach { option ->
                    ColorChoice(option, selected = colors == option, onClick = { colors = option }, Modifier.weight(1f))
                }
            }

            Section(stringResource(R.string.widget_config_show))
            SwitchRow(stringResource(R.string.widget_config_show_total), showTotal) { showTotal = it }
            SwitchRow(stringResource(R.string.widget_config_show_login), showLogin) { showLogin = it }
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** The real widget, drawn by Glance exactly as the home screen will show it. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@Composable
private fun Preview(config: GraphConfig, snapshot: Snapshot, kind: Session.Kind, widgetSize: DpSize?) {
    val context = LocalContext.current
    val screen = with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp() } - 48.dp
    val size = widgetSize?.let { DpSize(min(it.width, screen), it.height) }
        ?: DpSize(min(320.dp, screen), (120 + 84 * (config.logins.size - 1)).dp)
    var views by remember { mutableStateOf<RemoteViews?>(null) }
    LaunchedEffect(config, snapshot, kind, size) {
        views = runCatching {
            GlanceRemoteViews().compose(context, size) {
                WidgetTheme { GraphWidgetContent(config, snapshot, kind, interactive = false) }
            }.remoteViews
        }.getOrNull()
    }
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(28.dp))
            .background(Brush.linearGradient(listOf(scheme.primaryContainer, scheme.tertiaryContainer)))
            .padding(vertical = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            factory = { FrameLayout(it) },
            update = { frame ->
                frame.removeAllViews()
                views?.let { frame.addView(it.apply(frame.context, frame)) }
            },
            modifier = Modifier.size(size),
        )
    }
}

@Composable
private fun Section(title: String) {
    Text(
        title, Modifier.padding(start = 16.dp, end = 16.dp, top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun LoginRow(login: String, entry: CalendarEntry?, canRemove: Boolean, onRemove: () -> Unit) {
    val name = when {
        login != GraphConfig.ME -> "@$login"
        entry?.login != null -> stringResource(R.string.widget_config_me, entry.login)
        else -> stringResource(R.string.widget_you)
    }
    val status = when {
        entry == null -> stringResource(R.string.widget_loading)
        entry.problem == GraphProblem.NOT_FOUND -> stringResource(R.string.widget_user_not_found, login)
        entry.problem == GraphProblem.SIGN_IN -> stringResource(R.string.widget_sign_in)
        !entry.hasData -> stringResource(R.string.widget_waiting)
        else -> pluralStringResource(R.plurals.widget_total_year, entry.total, NumberFormat.getIntegerInstance().format(entry.total))
    }
    val problem = entry?.problem == GraphProblem.NOT_FOUND
    ListItem(
        headlineContent = { Text(name) },
        supportingContent = { Text(status, color = if (problem) MaterialTheme.colorScheme.error else Color.Unspecified) },
        trailingContent = if (canRemove) {
            { IconButton(onClick = onRemove) { Icon(Icons.Default.Close, stringResource(R.string.widget_config_remove, name)) } }
        } else null,
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
    )
}

@Composable
private fun AddLogin(logins: List<String>, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val login = text.trim().removePrefix("@").removePrefix("https://github.com/").trimEnd('/')
    val valid = GitHubLinks.isLogin(login)
    val duplicate = logins.any { it.equals(login, ignoreCase = true) }
    val error = when {
        login.isEmpty() -> null
        !valid -> stringResource(R.string.widget_config_invalid)
        duplicate -> stringResource(R.string.widget_config_duplicate)
        else -> null
    }
    fun add() {
        if (valid && !duplicate) {
            onAdd(login)
            text = ""
        }
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text(stringResource(R.string.widget_config_add_person)) },
                placeholder = { Text(stringResource(R.string.widget_config_login_hint)) },
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { add() }),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = ::add, enabled = valid && !duplicate) {
                Icon(Icons.Default.Add, stringResource(R.string.widget_config_add_person))
            }
        }
        if (GraphConfig.ME !in logins) {
            TextButton(onClick = { onAdd(GraphConfig.ME) }) { Text(stringResource(R.string.widget_config_add_me)) }
        }
    }
}

/** A choice with a few squares in its colours, so the difference is visible before choosing. */
@Composable
private fun ColorChoice(option: GraphColors, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val swatch = swatch(LocalContext.current, option, isSystemInDarkTheme(), MaterialTheme.colorScheme.onSurface)
    val border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    Surface(
        onClick = onClick, selected = selected, modifier = modifier, shape = RoundedCornerShape(16.dp), border = border,
        color = if (selected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surface,
    ) {
        Column(Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                swatch.forEach { Box(Modifier.size(12.dp).clip(RoundedCornerShape(3.dp)).background(it)) }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    when (option) {
                        GraphColors.GITHUB -> R.string.widget_colors_github
                        GraphColors.DYNAMIC -> R.string.widget_colors_dynamic
                        GraphColors.MONOCHROME -> R.string.widget_colors_mono
                    },
                ),
                style = MaterialTheme.typography.labelMedium, maxLines = 2,
            )
        }
    }
}

private fun swatch(context: Context, option: GraphColors, dark: Boolean, onSurface: Color): List<Color> = when (option) {
    GraphColors.GITHUB -> if (dark) listOf(0xFF151B23, 0xFF033A16, 0xFF196C2E, 0xFF2EA043, 0xFF56D364).map(::Color)
    else listOf(0xFFEFF2F5, 0xFFACEEBB, 0xFF4AC26B, 0xFF2DA44E, 0xFF116329).map(::Color)
    GraphColors.DYNAMIC -> {
        val primary = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context).primary else dynamicLightColorScheme(context).primary
        } else if (dark) Color(0xFF4493F8) else Color(0xFF0969DA)
        listOf(onSurface.copy(alpha = 0.1f)) + listOf(0.3f, 0.5f, 0.75f, 1f).map { primary.copy(alpha = it) }
    }
    GraphColors.MONOCHROME -> listOf(0.1f, 0.3f, 0.5f, 0.72f, 1f).map { onSurface.copy(alpha = it) }
}

@Composable
private fun SwitchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    ListItem(
        headlineContent = { Text(title) },
        trailingContent = { Switch(checked, onChange) },
        colors = ListItemDefaults.colors(containerColor = Color.Transparent),
        modifier = Modifier.fillMaxWidth(),
    )
}
