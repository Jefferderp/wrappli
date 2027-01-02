# ⚠️ CUSTOM FORK OF WRAPPLI — REDUCED SECURITY

> [!WARNING]
> **This is not an official [Wrappli](https://github.com/arikw/wrappli) build.** Apps made with this fork can request microphone access from **unencrypted HTTP pages**. Someone on the network path can change the page you trust, inject recording code or intercept audio sent over HTTP. **Use HTTPS whenever possible.** Deny unexpected prompts.
>
> The app name **Wrappli**, package **`net.wzmn.wrappli`** and filename **`wrappli.apk`** match upstream. **The signing key does not.** Android cannot install this manager alongside or over the official one. **Before uninstalling, use Settings → Backup… and verify you have the backup file and password.** It contains the key needed to update your generated apps. Restore it in the new manager.

[Download this fork](https://github.com/Jefferderp/wrappli/releases) · [HTTP microphone setup and limitations](HTTP-MIC.md) · [Official project](https://github.com/arikw/wrappli)

**Modified December 2026:** The HTTP microphone bridge uses Wrappli’s site permissions and Android microphone permission. **Allow on every visit** lets that HTTP origin start recording again without a prompt, even if the page has been tampered with. It does not enable camera access or make HTTP secure. Rebuild existing web apps to use it. The manager checks this fork for updates, not upstream.

<img src="docs/images/cover.webp" width="100%" alt="Wrappli: any website as its own Android app">

# Wrappli

Turn websites into standalone Android apps, each one a real, separate app.

Share a link to Wrappli (or type an address), check the name, icon and color it read from the
site, and tap **Create app**. Wrappli builds the app right on your phone and installs it. No
computer, no server, no account.

## Screenshots

<p><img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1_home.png" width="140" alt="Your apps"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2_new_app.png" width="140" alt="New app"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3_app_menu.png" width="140" alt="An app and its menu"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4_edit.png" width="140" alt="Edit an app"> <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/5_icon_color.png" width="140" alt="Choosing the icon's background"></p>

## Why separate apps

To Android, every app Wrappli creates is a different app. That is what makes it more than a
home-screen shortcut:

- **Its own network route.** Firewalls and VPN apps that work per app (RethinkDNS, for example)
  can send each site through a different connection, such as work sites through the work VPN.
- **Its own storage.** Sign-ins and site data of one app are invisible to the others and to your
  browser. Your browser can stay in incognito while these apps stay signed in.
- **Copies.** A second app for the same site, for a second account.

## Features

**Making apps**

- **Quick setup**: share a link, or type an address or a site's name, and the name, icon and colors are filled in
- **HTML files**: make an app from an HTML file on your phone
- **Multiple accounts**: each app has its own sign-ins and storage, and you can make copies of an app
- **Icon editor**: one of the site's icons or your own picture, with background, size, shape and color
- **Default settings**: what new apps start with, also for the apps you already have
- **Sharing**: send an app with its settings as a link
- **Updates**: update all your apps at once and stay signed in
- **Backup**: save your apps and their settings in a password-protected file
- **Home screen widget**: your apps, the most used first

**Reading and browsing**

- **Layout**: a header bar, a floating menu button or no menu at all, with or without the system bars
- **Dark mode**: for each app, also on sites that don't have one
- **Reader view**: only the article's text and pictures
- **Zoom and text size**: pinch to zoom works on every site
- **Find in page**: search for words on the page you're reading
- **Print**: print a page or save it as a PDF
- **Downloads and uploads**: save files, pictures and videos, and send files to sites
- **Desktop site**: see the version made for computers
- **Auto refresh**: reloads the page at the interval you set
- **Offline use (experimental)**: pages you visited can open without a connection

**Ad blocking and add-ons**

- **Ad blocking**: blocks ads, trackers and "get our app" banners, with the filter lists you choose
- **User scripts**: add them from Greasy Fork, a link or a file
- **Extensions (experimental)**: Chrome and Firefox extensions, such as uBlock Origin, added once and turned on in the apps you choose

**Video, sound and notifications**

- **Push notifications**: from sites that offer them, also while the app is closed
- **Background playback**: sound keeps playing with the screen off, with lock screen controls
- **Picture-in-picture**: a video you're watching continues in a small floating window
- **Full-screen video**: turns with the video's shape, or as you hold the phone (from 0.1.14)

**Links and files**

- **Link handling**: links to a site open in its app, and links to other sites can open in their own apps or in the browser, with exceptions you set (exceptions from 0.1.14)
- **File handling**: apps of sites that open files, such as Photopea, can appear in Android's "Open with" (from 0.1.14)

**Privacy and security**

- **VPN friendly**: VPN and firewall apps that work per app, such as RethinkDNS, can treat each site separately
- **Passwords and passkeys**: each app can save and fill its own, encrypted on your phone (off until you turn it on)
- **App lock**: opens with your fingerprint, face or screen lock
- **Incognito**: an app can forget everything each time it closes
- **Site permissions**: allow the camera, microphone and location for each site
- **Unencrypted connections**: allowing HTTP also lets HTTP sites request microphone access in this fork. See [HTTP microphone limitations](HTTP-MIC.md).

**Devices and languages**

- **Android TV (beta)**: use Wrappli and its apps with the remote, jumping between links or moving a pointer
- **Languages**: 21, and each app can have its own

## What these apps are not

They are WebView apps, not full Progressive Web Apps:

- **Notifications only from sites that send them.** A site must offer push notifications itself
  (Telegram Web does, for example). Some sites offer them only in a desktop browser, and Gmail's
  mobile site has none. Background sync, badging and similar PWA APIs are not available.
- **Notifications go through Mozilla's push server**, the one Firefox uses. Wrappli keeps one connection
  to it for all your apps, only if you allow a site to notify you. Each message is encrypted for the
  app on your phone.
- Shared files are not passed to sites yet, only text and links.
- Not yet: sites that ask for a password in a browser dialog (HTTP authentication).
- The floating video window does not work well with every site.

## The signing key: back it up

All your apps are signed on the phone with one key that Wrappli creates. Android only accepts an
update signed with the same key. **If the key is lost (Wrappli uninstalled, phone reset without a
backup), your apps can never be updated again**: only removed and created anew, losing their
data. So make a backup: Wrappli's **Settings** (the gear) → **Backup…** saves the key and the settings of all your
apps in one password-protected file; **Restore…** on a new phone brings them back and installs the
apps again. Android's own backup works too, when it is end-to-end encrypted (Seedvault). Sign-ins, saved
passwords and passkeys, and site data stay inside each app and are not in the backup, and neither are
extensions.

## Install this fork

Download **wrappli.apk** from [this fork’s releases](https://github.com/Jefferderp/wrappli/releases) on Android 10 or later (Android 9 support is experimental starting with `0.1.14-beta.2`). If you used the earlier separate “Wrappli Mic” build, back up there and restore here. Do not uninstall the web apps themselves.

Verify `sha256sum -c SHA256SUMS` in the download directory. With Android SDK `apksigner verify --print-certs wrappli.apk`, look for this fork’s signing certificate SHA-256:

```
127c8dab7c140668681151fc2e90cef443dd0e986fc766a25f930cb7eff063e5
```

[GitHub Actions](.github/workflows/release.yml) checks daily at **06:23 UTC** for **stable upstream releases only**. Releases must be published, not marked as pre-releases on GitHub, and tagged `vX.Y.Z`. The workflow skips alpha, beta, RC and other suffixed tags even if mislabeled. It processes one pending stable release per run in publication order. The workflow tests and builds without signing secrets, signs separately, and publishes only after verifying the tested commit. The fork maintains its own `README.md` and `.github/` so upstream edits cannot replace the security warning, download links, signing instructions or workflows. Other merge conflicts and failed tests stop publication. Automatic builds rely on trust in upstream code; they are not a manual security review.

Release notes copy the exact Markdown from the matching [upstream release](https://github.com/arikw/wrappli/releases). The daily check also syncs later edits to all builds of that version, including older betas, without replacing the APKs. The fork warning stays in the release title.

When no stable upstream release is pending, the workflow audits the highest published fork build (including betas) on the first run and every 30 UTC calendar days after the last [successful audit commit](.github/release-audit.md). It verifies the downloaded APK against `SHA256SUMS`, the pinned signing certificate, package identity, version, alignment and the tagged HTTP microphone bridge. Only a successful audit updates the report. This activity helps keep scheduled workflows active. Failures leave the audit due for the next daily check.

For a manual check without merging or releasing, run the workflow on `http-mic` with **`maintenance_only`** selected. It observes the same due date and takes precedence over `fork_update`. A manual `fork_update` can rebuild only a stable base. While the latest fork build is beta-based, it waits for a normal sync to merge a stable release.

## For developers

Fork build instructions: [HTTP-MIC.md](HTTP-MIC.md). Upstream development and release procedures (not this fork’s): [`docs/DEVELOPMENT.md`](docs/DEVELOPMENT.md),
[`docs/RELEASING.md`](docs/RELEASING.md). Contributions: [`CONTRIBUTING.md`](CONTRIBUTING.md).

## License

Copyright (C) 2026 Arik W. (https://wzmn.net)

Free software under the **GNU General Public License v3.0 or later** ([`LICENSE`](LICENSE)). A
license offered by upstream covers upstream code only. This fork’s changes are GPL-3.0-or-later. See upstream’s [`LICENSING.md`](LICENSING.md).
