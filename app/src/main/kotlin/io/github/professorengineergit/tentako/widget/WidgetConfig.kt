package io.github.professorengineergit.tentako.widget

import io.github.professorengineergit.tentako.core.GitHubLinks
import io.github.professorengineergit.tentako.core.Reason
import kotlinx.serialization.Serializable

/** Every kind of widget Tentako has. The builder shows only the options a kind uses. */
enum class WidgetKind {
    GRAPH, INBOX, BADGE, REVIEWS, PULLS, CI, SEARCH, ACTIONS;

    /** Kinds that list issues, pull requests or notifications, row by row. */
    val isList: Boolean get() = this == INBOX || this == PULLS || this == SEARCH || this == CI

    /** Kinds that need something chosen before they can show anything. */
    val needsSetup: Boolean get() = this == CI || this == SEARCH
}

@Serializable
enum class Density { COMPACT, COMFORTABLE, SPACIOUS }

/** What a row shows besides its title. */
@Serializable
enum class Field { REPO, NUMBER, AUTHOR, TIME, LABELS, REASON, STATE }

@Serializable
enum class Backdrop { SURFACE, TONAL, ACCENT, TRANSPARENT }

/** The highlight colour. WALLPAPER follows the system's colours from Android 12 on. */
@Serializable
enum class Accent { WALLPAPER, GITHUB, GREEN, PURPLE, ORANGE, PINK, MONO }

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** What tapping a part of a widget does. DEFAULT is the natural target: the item, the inbox, the profile. */
@Serializable
enum class Tap { DEFAULT, APP, REFRESH, CONFIGURE, NOTHING }

/** Notification reasons the inbox widget can be limited to. Empty means all. */
@Serializable
enum class InboxFilter(val reason: Reason) { REVIEW(Reason.REVIEW_REQUESTED), MENTION(Reason.MENTION), ASSIGN(Reason.ASSIGN), OWN(Reason.AUTHOR) }

/** Whose pull requests the pull request widget lists. */
@Serializable
enum class PullsScope { REVIEW_REQUESTED, CREATED, ASSIGNED }

@Serializable
enum class SearchType { ISSUES, REPOSITORIES }

/** Buttons of the quick actions widget. */
@Serializable
enum class QuickAction { NEW_ISSUE, NEW_REPO, SEARCH, INBOX, PULLS, EXPLORE, PROFILE, REFRESH }

/** How a widget looks. Shared by every kind. */
@Serializable
data class WidgetStyle(
    /** 1 is the normal text size; the builder offers 0.8 to 1.4. */
    val textScale: Float = 1f,
    val density: Density = Density.COMFORTABLE,
    /** Corner radius in dp, or [SYSTEM_CORNERS] for the launcher's own. */
    val corners: Int = SYSTEM_CORNERS,
    val backdrop: Backdrop = Backdrop.SURFACE,
    /** Background opacity in percent. */
    val opacity: Int = 100,
    val accent: Accent = Accent.WALLPAPER,
    val theme: ThemeMode = ThemeMode.SYSTEM,
    /** Own title for the header; empty keeps the kind's name. */
    val title: String = "",
    val showHeader: Boolean = true,
) {
    /** The plain look that lets the system's live wallpaper colours through unchanged. */
    val isSystemLook: Boolean
        get() = accent == Accent.WALLPAPER && theme == ThemeMode.SYSTEM && backdrop == Backdrop.SURFACE && opacity >= 100

    fun normalized() = copy(
        textScale = textScale.coerceIn(MIN_SCALE, MAX_SCALE),
        corners = if (corners == SYSTEM_CORNERS) corners else corners.coerceIn(0, MAX_CORNERS),
        opacity = opacity.coerceIn(0, 100),
        title = title.trim().take(MAX_TITLE),
    )

    companion object {
        const val SYSTEM_CORNERS = -1
        const val MAX_CORNERS = 36
        const val MIN_SCALE = 0.8f
        const val MAX_SCALE = 1.4f
        const val MAX_TITLE = 40
        val SIZES = listOf(0.88f, 1f, 1.15f)
    }
}

/** Everything one widget can be set to, apart from what the contribution graph adds in [GraphConfig]. */
@Serializable
data class WidgetConfig(
    val style: WidgetStyle = WidgetStyle(),
    val fields: Set<Field> = DEFAULT_FIELDS,
    /** At most this many rows; 0 shows as many as fit. */
    val rows: Int = 0,
    val refreshMinutes: Int = 60,
    val headerTap: Tap = Tap.DEFAULT,
    val bodyTap: Tap = Tap.DEFAULT,
    val showRefresh: Boolean = true,
    /** Inbox: a button that marks everything shown as read, after a second tap to confirm. */
    val showMarkAll: Boolean = true,
    val unreadOnly: Boolean = true,
    val filters: Set<InboxFilter> = emptySet(),
    val pulls: PullsScope = PullsScope.REVIEW_REQUESTED,
    /** CI: the repositories whose latest workflow run is shown. */
    val repos: List<String> = emptyList(),
    val searchType: SearchType = SearchType.ISSUES,
    val query: String = "",
    val actions: List<QuickAction> = DEFAULT_ACTIONS,
    /** Quick actions: where "New issue" opens. Empty asks in the app. */
    val issueRepo: String = "",
) {
    fun normalized() = copy(
        style = style.normalized(),
        rows = rows.coerceIn(0, MAX_ROWS),
        refreshMinutes = REFRESH_CHOICES.minBy { kotlin.math.abs(it - refreshMinutes) },
        repos = repos.filter(GitHubLinks::isRepository).distinctBy { it.lowercase() }.take(MAX_REPOS),
        query = query.trim().take(MAX_QUERY),
        actions = actions.distinct(),
        issueRepo = issueRepo.trim().takeIf(GitHubLinks::isRepository).orEmpty(),
    )

    companion object {
        const val MAX_ROWS = 20
        const val MAX_REPOS = 8
        const val MAX_QUERY = 256
        val DEFAULT_FIELDS = setOf(Field.REPO, Field.NUMBER, Field.TIME, Field.REASON, Field.LABELS)
        val DEFAULT_ACTIONS = listOf(QuickAction.INBOX, QuickAction.SEARCH, QuickAction.NEW_ISSUE, QuickAction.NEW_REPO)
        /** Android runs background work at most every 15 minutes. */
        val REFRESH_CHOICES = listOf(15, 30, 60, 180, 360, 720)

        /** A sensible start for each kind. */
        fun defaultFor(kind: WidgetKind): WidgetConfig = when (kind) {
            WidgetKind.GRAPH -> WidgetConfig(showRefresh = false)
            WidgetKind.BADGE -> WidgetConfig(style = WidgetStyle(backdrop = Backdrop.ACCENT), showRefresh = false)
            WidgetKind.REVIEWS -> WidgetConfig(showRefresh = false)
            WidgetKind.PULLS -> WidgetConfig(fields = setOf(Field.REPO, Field.NUMBER, Field.TIME, Field.LABELS, Field.STATE))
            WidgetKind.SEARCH -> WidgetConfig(
                fields = setOf(Field.REPO, Field.NUMBER, Field.AUTHOR, Field.TIME, Field.LABELS),
                query = "is:open is:issue involves:@me",
            )
            WidgetKind.CI -> WidgetConfig(fields = setOf(Field.TIME, Field.STATE))
            WidgetKind.ACTIONS -> WidgetConfig(showRefresh = false, style = WidgetStyle(showHeader = false))
            WidgetKind.INBOX -> WidgetConfig()
        }
    }
}
