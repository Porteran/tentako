# Tentako

A free and open source Android client for GitHub, built for people who want to get real work done on a phone.

**Status: early development.** It runs, but it is not ready for daily use and there is no release yet.

<p>
  <img src="docs/screenshots/inbox.png" width="260" alt="Inbox with unread notifications">
  <img src="docs/screenshots/detail.png" width="260" alt="Pull request with an SVG badge, task list, table and comments">
</p>

## What works today

- Notification inbox: swipe right for done, swipe left for read, filter by reason
- Relative or exact dates
- Issues and pull requests with comments, rendered Markdown and SVG images
- github.com links: share them to Tentako, or allow Tentako under "Open by default"
- Demo mode, so you can look around without an account

## Sign in

Paste a classic personal access token with the `notifications`, `repo` and `read:org` scopes.
The token is encrypted with a key from the Android Keystore and sent to GitHub only.

Browser sign-in (OAuth device flow) is built in and needs a client ID. To enable it in your own
build, register an OAuth app on GitHub with device flow turned on and set
`tentako.githubClientId` in `gradle.properties`.

Note that Markdown images load from the hosts named in the text, so those hosts can see your IP address.

## Build

You need Android Studio (or JDK 21 and the Android SDK).

```bash
./gradlew :core:test :app:assembleFdroidDebug
```

There are two flavors: `fdroid` stays free of proprietary libraries, `play` is for Google Play.

## Plans

See the [roadmap](docs/ROADMAP.md).

## Contributing

Issues and pull requests are welcome. For larger changes, please open an issue first.

## License

[GPL-3.0](LICENSE). Tentako is an independent project and is not affiliated with or endorsed by GitHub.
