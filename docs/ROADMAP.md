# Roadmap

The order follows what people miss most in GitHub's own mobile app. Vote counts are from
[GitHub Community, category Mobile](https://github.com/community/community/discussions/categories/mobile),
as of December 2026.

## Next: foundation

- [ ] Local cache, so the inbox opens instantly and works offline
- [ ] Paging for notifications and comments, conditional requests, rate limit handling
- [ ] Survive being closed in the background (current screen, pending sign-in)
- [ ] Open links inside comments and file paths natively where possible

## Inbox

- [ ] "Needs you" above "for your information"
- [ ] Undo, snooze, multi-select, mute
- [ ] Background checks and system notifications with actions
- [ ] Optional push through UnifiedPush and a self-hostable relay

## Reading

- [x] SVG images in Markdown
- [x] Exact dates ([232 votes](https://github.com/orgs/community/discussions/5972))
- [ ] SVG files in the file viewer ([discussion](https://github.com/orgs/community/discussions/107542))
- [ ] Mermaid ([discussion](https://github.com/orgs/community/discussions/214195)) and LaTeX ([57 votes](https://github.com/orgs/community/discussions/41372))
- [ ] Private repository images, relative paths, light and dark image variants

## Review and pull requests

- [ ] Diff viewer with viewed files, file filter, ignore whitespace, landscape side by side
- [ ] Line and multi-line comments, suggestions, approve, request changes
- [ ] Merge, draft and ready ([61 votes](https://github.com/orgs/community/discussions/13953)), create pull requests ([164 votes](https://github.com/orgs/community/discussions/6348))

## Actions and more

- [ ] Workflow runs, logs, re-run, approve ([46 votes](https://github.com/orgs/community/discussions/110751))
- [ ] Gists ([109 votes](https://github.com/orgs/community/discussions/18795)), wiki ([146 votes](https://github.com/orgs/community/discussions/9566))
- [ ] Repository browser, search, releases, profile editing
- [ ] Multiple accounts and GitHub Enterprise Server, later Forgejo and GitLab, later iOS

## Widgets

- [ ] Inbox count and the newest threads
- [ ] Reviews waiting for you
- [ ] CI status of a repository you pick
- [ ] Contribution graph

## Design

- [ ] A proper visual identity and icon
- [ ] Denser inbox rows that show type, state, CI and the latest comment
- [ ] Pull request header with branches, checks and reviewers, actions within thumb reach
- [ ] Smooth transitions, predictive back, two panes on tablets and foldables

## Calm and control

- [ ] No AI tab and nothing forced into the navigation ([140 votes](https://github.com/orgs/community/discussions/189689))
- [ ] Choose which links open in the app ([109 votes](https://github.com/orgs/community/discussions/10108))

## Principles

- Native for daily work, the real web page (in your browser) for rare and complex settings
- Nothing you did not ask for in the navigation
- No tracking

## Not possible through GitHub's public API

Instant push straight from GitHub, attaching files to issues, reading job summaries, and approving
GitHub sign-ins. Tentako cannot offer these as long as there is no API.
