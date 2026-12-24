# Signing in

There are two ways: with your browser, or with a token you create yourself. Your password never reaches Tentako.

The token is encrypted with a key from the Android Keystore and sent to GitHub only.

You can also look around first. The demo and the guest mode need no account.

## With your browser

Tap **Sign in with GitHub**. GitHub opens in your browser and asks for a short code that Tentako shows you. This is GitHub's OAuth device flow, and it works on github.com only.

GitHub's page asks for a lot. That is because GitHub has no smaller permissions for private repositories and notifications. Tentako only does what you tap.

## With a token

Tap **Token or Enterprise Server** and create a classic personal access token. The link in the app fills in the permissions for you. Copy the token and paste it into Tentako.

This is also the way to sign in to GitHub Enterprise Server.

## The permissions

Both ways use the same list.

| Scope | What Tentako uses it for |
|---|---|
| `notifications` | Your inbox: read notifications, mark them as read or done, mute them |
| `repo` | Code, issues, pull requests and settings, also in private repositories |
| `read:org` | Your organizations and their members |
| `user` | Edit your profile, follow people |
| `gist` | Create and edit gists |
| `workflow` | Change workflow files |
| `security_events` | Lets the Security screen list alerts of private repositories |
| `project` | Lets you move cards on project boards |

Tentako does not ask for `delete_repo`. Deleting a repository opens GitHub's settings page.

If a scope is missing, the rest still works. Tentako tells you when GitHub refuses something because of it. Signing in again adds the missing one.

## Your own OAuth app

The official builds use Tentako's own OAuth app. Its client ID is public and set in `gradle.properties`.

To use your own, register an OAuth app on GitHub with device flow turned on and change `tentako.githubClientId` there.

## Images and your IP address

Images in issues and pull requests, and in the comments below them, come through GitHub's image proxy. Markdown images elsewhere, for example in a README, load from the hosts named in the text, so those hosts can see your IP address. You can turn images off in the settings.
