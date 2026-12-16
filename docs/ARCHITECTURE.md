# Architecture

Tentako has two modules.

| Module | What it is | Depends on Android |
|---|---|---|
| `core` | GitHub API client, models, link routing, network resilience | No, plain Kotlin/JVM |
| `app` | The Android app: screens, storage, widgets, background work | Yes |

Keeping `core` free of Android means its logic runs in fast unit tests and could later serve other
platforms.

## core

| File | Purpose |
|---|---|
| `GitHubApi.kt` | Every call to GitHub. Reads return `Loaded<T>`: the value, when it was fetched, and whether it is a saved copy (`stale`). |
| `Http.kt` | The OkHttp setup. `CacheFallback` serves the saved copy when offline or rate limited; `RateLimits` reads GitHub's limit headers and stops asking once a limit is used up. |
| `Models.kt` | Notifications, threads, comments, work items, contribution calendar. |
| `GitHubLinks.kt` | Turns github.com links into app destinations and validates owner and repository names. |
| `Images.kt` | Swaps image addresses for GitHub's image proxy, or turns images into links. |
| `DeviceFlow.kt` | Browser sign-in (OAuth device flow). |

### Not getting rate limited

- Answers are cached on disk. A refresh sends the ETag; an unchanged answer comes back as `304`,
  which GitHub does not count against the limit.
- GraphQL answers cannot be HTTP-cached, so `ResponseStore` keeps the last one.
- Once a limit is used up, `RateLimits` blocks that resource until it resets, and the saved copy
  is shown instead, with a note saying so.

## app

```
app/src/main/kotlin/io/github/professorengineergit/tentako/
├── MainActivity.kt         entry point, incoming links and shares
├── TentakoApplication.kt   starts AppGraph
├── Web.kt                  opens web pages in a themed in-app tab or the browser
├── data/                   state that outlives a screen
│   ├── AppGraph.kt         creates and holds the shared objects (simple manual wiring)
│   ├── Session.kt          signed out, demo or account; the token
│   ├── TokenStore.kt       token encrypted with the Android Keystore
│   ├── Settings.kt         all settings with their defaults
│   ├── Outbox.kt           every change to GitHub (see below)
│   ├── Drafts.kt           comment drafts
│   ├── Snoozes.kt          snoozed notifications (only on this device)
│   ├── Connectivity.kt     online and unmetered
│   └── Demo.kt             sample data for demo mode
├── ui/                     Compose screens and their view models
├── widget/                 home screen widgets (Glance)
└── background/             background checks and system notifications
```

### The outbox

Nothing is sent to GitHub straight from a button. A change (mark done, mark read, comment, close,
reopen) goes into the `Outbox`, which

1. waits for the undo window (the snackbar's Undo removes it again),
2. stores it, so closing the app or restarting the phone loses nothing,
3. sends it, and if there is no connection, waits for one (WorkManager),
4. when a comment's answer got lost on the way, checks on GitHub whether it arrived before sending
   again, so a comment is never posted twice,
5. keeps changes GitHub refused, with the reason, until the person retries or discards them.

The screens show pending changes right away, so the app feels instant.

### Offline

Every screen shows the saved copy with a banner ("Offline. Showing the copy from 10 min ago.")
instead of an error. Only when nothing was ever saved does a screen show an empty state with
Try again. Web pages are not opened while offline; a note says why.

### Navigation

`MainViewModel` keeps a small back stack of `Route`s, saved in `SavedStateHandle`, so the current
screen survives Android closing the app in the background. Links from Markdown, shares and other
apps all go through `MainViewModel.openLink`, which decides between a native screen and the web.

### Where does my change go?

| I want to... | Look at |
|---|---|
| call a new GitHub endpoint | `core/GitHubApi.kt`, plus a test in `core/src/test` |
| add a setting | `data/Settings.kt` (field, default, read and write) and `ui/SettingsScreen.kt` |
| add a screen | a `Route` in `ui/MainViewModel.kt`, the screen in `ui/`, the `when` in `ui/TentakoApp.kt` |
| change something on GitHub | a new `Outbox.Kind` and its case in `Outbox.send` |
| add an icon | `ui/Icons.kt` |
