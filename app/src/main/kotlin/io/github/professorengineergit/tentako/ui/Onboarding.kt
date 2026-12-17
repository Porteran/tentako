package io.github.professorengineergit.tentako.ui

import android.Manifest
import android.content.Context
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.toShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import kotlinx.coroutines.flow.drop
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.professorengineergit.tentako.R
import io.github.professorengineergit.tentako.data.AppGraph
import io.github.professorengineergit.tentako.data.LayoutMode
import io.github.professorengineergit.tentako.data.Palette
import io.github.professorengineergit.tentako.data.ThemeMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Remembers whether the first-run screens were seen. People who already used the app before these
 * screens existed (they have a session but no record) skip the set-up.
 */
object Onboarding {
    private lateinit var prefs: android.content.SharedPreferences
    private val welcomedFlow = MutableStateFlow(true)
    private val setupFlow = MutableStateFlow(true)
    val welcomed: StateFlow<Boolean> = welcomedFlow.asStateFlow()
    val setupDone: StateFlow<Boolean> = setupFlow.asStateFlow()

    fun init(context: Context, signedIn: Boolean) {
        prefs = context.getSharedPreferences("onboarding", Context.MODE_PRIVATE)
        val known = prefs.contains("welcomed")
        welcomedFlow.value = if (known) prefs.getBoolean("welcomed", false) else signedIn
        setupFlow.value = if (prefs.contains("setup")) prefs.getBoolean("setup", false) else signedIn
    }

    fun finishWelcome() { prefs.edit().putBoolean("welcomed", true).apply(); welcomedFlow.value = true }
    fun finishSetup() { prefs.edit().putBoolean("setup", true).apply(); setupFlow.value = true }

    /** After signing out the next person gets the full tour again, but not the welcome pages. */
    fun resetSetup() { prefs.edit().putBoolean("setup", false).apply(); setupFlow.value = false }
}

private class Feature(val icon: ImageVector, val label: Int)

private val FEATURES = listOf(
    Feature(TentakoIcons.IssueOpen, R.string.onb_f_issues),
    Feature(TentakoIcons.PullRequest, R.string.onb_f_pulls),
    Feature(Icons.Outlined.Create, R.string.onb_f_code),
    Feature(TentakoIcons.Checks, R.string.onb_f_actions),
    Feature(TentakoIcons.Inbox, R.string.onb_f_inbox),
    Feature(Icons.Outlined.Person, R.string.onb_f_profile),
)

private class Tip(val icon: ImageVector, val title: Int, val text: Int)

private val TIPS = listOf(
    Tip(Icons.Outlined.Create, R.string.onb_t_layout, R.string.onb_t_layout_text),
    Tip(Icons.Outlined.Notifications, R.string.onb_t_settings, R.string.onb_t_settings_text),
    Tip(TentakoIcons.Checks, R.string.onb_t_widgets, R.string.onb_t_widgets_text),
)

private const val PAGES = 2

/** Two short pages before the sign-in: what you can do, and how to make it yours. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun WelcomeScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val last = pager.currentPage == PAGES - 1
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.drop(1).collect { haptics.performHapticFeedback(HapticFeedbackType.ContextClick) }
    }
    Column(modifier.fillMaxSize().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.ContextClick); onDone() }) { Text(stringResource(R.string.onb_skip)) }
        }
        HorizontalPager(pager, Modifier.weight(1f)) { index ->
            val visible = pager.currentPage == index
            Column(
                Modifier.fillMaxSize().widthIn(max = 480.dp).graphicsLayer {
                    val offset = (pager.currentPage - index) + pager.currentPageOffsetFraction
                    alpha = 1f - kotlin.math.abs(offset).coerceIn(0f, 1f) * 0.6f
                    translationX = -offset * 60f
                },
                verticalArrangement = Arrangement.spacedBy(20.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Hero(index, visible)
                Text(
                    stringResource(if (index == 0) R.string.onb_1_title else R.string.onb_2_title),
                    style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                )
                if (index == 0) {
                    Text(stringResource(R.string.onb_1_text), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    FeatureGrid(visible)
                } else {
                    TipList(visible)
                }
            }
        }
        Row(Modifier.padding(vertical = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(PAGES) { i ->
                val on = i == pager.currentPage
                val width by animateDpAsState(if (on) 28.dp else 8.dp, spring(dampingRatio = 0.6f, stiffness = 500f), label = "dot")
                Box(
                    Modifier.size(width = width, height = 8.dp).clip(CircleShape)
                        .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
                )
            }
        }
        Button(
            onClick = {
                haptics.performHapticFeedback(HapticFeedbackType.ContextClick)
                if (last) onDone() else scope.launch { pager.animateScrollToPage(pager.currentPage + 1) }
            },
            modifier = Modifier.fillMaxWidth().widthIn(max = 480.dp),
        ) { Text(stringResource(if (last) R.string.onb_start else R.string.onb_next)) }
    }
}

/** A slowly turning Material shape with the page's icon, popping in with a spring. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Hero(index: Int, visible: Boolean) {
    val pop by animateFloatAsState(if (visible) 1f else 0.7f, spring(dampingRatio = 0.45f, stiffness = 300f), label = "pop")
    val turn = rememberInfiniteTransition(label = "turn").animateFloat(0f, 360f, infiniteRepeatable(tween(24000, easing = LinearEasing)), label = "angle")
    val shape = (if (index == 0) MaterialShapes.Cookie9Sided else MaterialShapes.Clover4Leaf).toShape()
    Box(Modifier.size(132.dp).graphicsLayer { scaleX = pop; scaleY = pop }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(132.dp).graphicsLayer { rotationZ = turn.value }.clip(shape).background(MaterialTheme.colorScheme.primaryContainer))
        Icon(
            if (index == 0) Icons.Outlined.Person else Icons.Outlined.Create, null,
            Modifier.size(52.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

@Composable
private fun FeatureGrid(visible: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FEATURES.chunked(3).forEachIndexed { row, items ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items.forEachIndexed { col, feature ->
                    val show by animateFloatAsState(
                        if (visible) 1f else 0f,
                        spring(dampingRatio = 0.55f, stiffness = 260f), label = "chip",
                    )
                    val delayed = ((show - (row * 3 + col) * 0.08f) / (1f - 0.4f)).coerceIn(0f, 1f)
                    Surface(
                        shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f).graphicsLayer { scaleX = 0.7f + 0.3f * delayed; scaleY = 0.7f + 0.3f * delayed; alpha = delayed },
                    ) {
                        Column(Modifier.padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(feature.icon, null, Modifier.size(26.dp), tint = MaterialTheme.colorScheme.onSecondaryContainer)
                            Text(stringResource(feature.label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TipList(visible: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        TIPS.forEachIndexed { i, tip ->
            val show by animateFloatAsState(if (visible) 1f else 0f, spring(dampingRatio = 0.7f, stiffness = 220f), label = "tip")
            val delayed = ((show - i * 0.12f) / 0.76f).coerceIn(0f, 1f)
            Surface(
                shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth().graphicsLayer { alpha = delayed; translationY = (1f - delayed) * 40f },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.tertiaryContainer, modifier = Modifier.size(44.dp)) {
                        Box(contentAlignment = Alignment.Center) { Icon(tip.icon, null, tint = MaterialTheme.colorScheme.onTertiaryContainer) }
                    }
                    Column {
                        Text(stringResource(tip.title), style = MaterialTheme.typography.titleSmall)
                        Text(stringResource(tip.text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}

/** After the first sign-in (or the demo): look, layout and notifications, each skippable by Done. */
@Composable
fun SetupScreen(onDone: () -> Unit, modifier: Modifier = Modifier) {
    val settings by AppGraph.settings.state.collectAsState()
    val context = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) Snacks.show(Snack(R.string.permission_denied))
    }
    Column(
        modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Text(stringResource(R.string.onb_setup_title), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(stringResource(R.string.onb_setup_text), color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text(stringResource(R.string.layout_title), style = MaterialTheme.typography.titleMedium)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                LayoutMode.entries.forEach { mode ->
                    val selected = settings.layout == mode
                    Column(
                        Modifier.clip(RoundedCornerShape(16.dp)).selectable(selected, role = Role.RadioButton) {
                            AppGraph.settings.update { it.copy(layout = mode) }
                        }.padding(4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        ) { LayoutPreview(mode, Modifier.padding(10.dp).size(width = 52.dp, height = 92.dp)) }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(layoutName(mode)), style = MaterialTheme.typography.labelMedium, maxLines = 1,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
            Text(stringResource(R.string.onb_layout_hint), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Text(stringResource(R.string.onb_look), style = MaterialTheme.typography.titleMedium)
            Choices(ThemeMode.entries, settings.theme, { when (it) {
                ThemeMode.SYSTEM -> R.string.onb_theme_system; ThemeMode.LIGHT -> R.string.onb_theme_light; ThemeMode.DARK -> R.string.onb_theme_dark
            } }) { v -> AppGraph.settings.update { it.copy(theme = v) } }
            Choices(Palette.entries, settings.palette, { when (it) {
                Palette.WALLPAPER -> R.string.onb_palette_wallpaper; Palette.GITHUB -> R.string.onb_palette_github; Palette.TENTAKO -> R.string.onb_palette_tentako
            } }) { v -> AppGraph.settings.update { it.copy(palette = v) } }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Outlined.Notifications, null)
                Text(stringResource(R.string.onb_notify), style = MaterialTheme.typography.titleMedium)
            }
            Text(stringResource(R.string.onb_notify_text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Choices(listOf(0, 30, 60), settings.backgroundMinutes.let { if (it in listOf(0, 30, 60)) it else 30 }, {
                when (it) { 0 -> R.string.onb_notify_off; 30 -> R.string.onb_notify_30; else -> R.string.onb_notify_60 }
            }) { v ->
                AppGraph.settings.update { it.copy(backgroundMinutes = v) }
                if (v > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) permission.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
            Text(stringResource(R.string.onb_later), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) { Text(stringResource(R.string.onb_done)) }
        }
    }
}

@Composable
private fun <T> Choices(options: List<T>, selected: T, label: (T) -> Int, onSelect: (T) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        options.forEachIndexed { i, option ->
            SegmentedButton(
                selected = option == selected, onClick = { onSelect(option) },
                shape = SegmentedButtonDefaults.itemShape(i, options.size),
            ) { Text(stringResource(label(option)), maxLines = 1) }
        }
    }
}
