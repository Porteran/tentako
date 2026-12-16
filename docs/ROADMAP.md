# Roadmap

The order follows what people miss most in GitHub's own mobile app. Vote counts are from
[GitHub Community, category Mobile](https://github.com/community/community/discussions/categories/mobile),
as of December 2026.

## Goal

Everything you do on github.com, on a phone, without switching to the browser and turning it
sideways: create a repository, edit a file, review and merge, re-run a workflow. GitHub's own app
covers a fraction of that. Tentako aims for all of it, with the known problems fixed, and lets you
shape the app the way you work.

## Your layout, your way

- [ ] Layouts to switch between: the default (Inbox, My work, Explore, You), a **maintainer mode**
      built around triage across your repositories, and a minimal reading mode
- [ ] Choose and order the tabs, bottom bar or top tabs, start screen per layout
- [ ] Quick switch between layouts from the top bar
- [ ] Settings redesigned in Material 3 Expressive: search, previews of what a setting changes,
      grouped cards
- [ ] Smoother motion: shared element transitions from lists into issues, pull requests and files

## Widgets

- [x] Contribution graph: several users in one widget, period, colours, totals
- [x] Inbox and reviews
- [ ] Widget builder: text size, density, which rows and counts, what a tap opens
      (app, a repository, a search, a web page), transparency, corner style
- [ ] More widgets: CI status of a repository, a search as a list, a repository's stars and issues

## Foundation

- [x] Local cache, so the inbox opens instantly and works offline
- [x] Paging for notifications and comments, conditional requests, rate limit handling
- [ ] Survive being closed in the background (current screen, pending sign-in)
- [ ] Open links inside comments and file paths natively where possible

## Inbox

- [x] "Needs you" above "for your information"
- [x] Undo and snooze; [ ] multi-select, mute
- [x] Background checks and system notifications with actions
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


## Design

- [ ] A proper visual identity and icon
- [ ] Denser inbox rows that show type, state, CI and the latest comment
- [ ] Pull request header with branches, checks and reviewers, actions within thumb reach
- [ ] Smooth transitions, predictive back, two panes on tablets and foldables

## Calm and control

- [x] No AI tab and nothing forced into the navigation ([140 votes](https://github.com/orgs/community/discussions/189689))
- [x] Choose which links open in the app ([109 votes](https://github.com/orgs/community/discussions/10108))

## Principles

- Native for daily work, the real web page (in your browser) for rare and complex settings
- Nothing you did not ask for in the navigation
- No tracking

## Not possible through GitHub's public API

Instant push straight from GitHub, attaching files to issues, reading job summaries, and approving
GitHub sign-ins. Tentako cannot offer these as long as there is no API.
