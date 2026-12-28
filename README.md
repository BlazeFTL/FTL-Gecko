<div align="center">

<img src="docs/ftl/banner.png" width="100%" alt="FTL Gecko" />

<br/>

<img src="docs/ftl/icon.svg" width="88" alt="FTL Gecko icon" />

# FTL Gecko

**A Firefox-engine Android browser for power users.**<br/>
[Clint Gecko](https://github.com/jhaiian/ClintGecko), patched with a Firefox-style menu, better extensions and faster tab control.

[![Build](https://github.com/BlazeFTL/FTL-Gecko/actions/workflows/BuildFork.yml/badge.svg)](https://github.com/BlazeFTL/FTL-Gecko/actions/workflows/BuildFork.yml)
![Android](https://img.shields.io/badge/Android-8.0%2B-8B5CF6?logo=android&logoColor=white)
![ABI](https://img.shields.io/badge/ABI-arm64--v8a-8B5CF6)
![GeckoView](https://img.shields.io/badge/Engine-GeckoView-8B5CF6?logo=firefoxbrowser&logoColor=white)
[![License](https://img.shields.io/badge/License-GPLv3-8B5CF6)](LICENSE)

[![Get the APK](https://img.shields.io/badge/Get%20the%20APK-Releases-160E2E?style=for-the-badge&logo=github&logoColor=white)](https://github.com/BlazeFTL/FTL-Gecko/releases/latest)

</div>

---

## Screenshots

<table>
  <tr>
    <td align="center" width="33%"><img src="docs/ftl/screenshots/menu.png" alt="Firefox-style menu" /><br/><sub><b>Firefox menu</b></sub></td>
    <td align="center" width="33%"><img src="docs/ftl/screenshots/extensions.png" alt="Extensions page" /><br/><sub><b>Extensions</b></sub></td>
    <td align="center" width="33%"><img src="docs/ftl/screenshots/mod-settings.png" alt="Mod Settings" /><br/><sub><b>Mod Settings</b></sub></td>
  </tr>
  <tr>
    <td align="center" width="33%"><img src="docs/ftl/screenshots/tabs.png" alt="Tab tray" /><br/><sub><b>Tab tray</b></sub></td>
    <td align="center" width="33%"><img src="docs/ftl/screenshots/tab-menu.png" alt="Tab tray menu" /><br/><sub><b>Tray menu</b></sub></td>
    <td align="center" width="33%"><img src="docs/ftl/screenshots/pin-home.png" alt="Pin to Home Screen" /><br/><sub><b>Pin options</b></sub></td>
  </tr>
</table>

---

## Features

### <img src="docs/ftl/icons/menu.svg" width="22" alt="" /> Firefox-style menu

- Compact corner menu with navigation row, **More** section and On/Off pills.
- Reorder or hide items with the pencil next to **Settings**.
- Turns on when a Firefox accent is selected: **Purple**, **Red** or **Blue**.

### <img src="docs/ftl/icons/extension.svg" width="22" alt="" /> Extensions

- Extensions page inside the menu with badges, sorting and toolbar pin.
- Long press an extension to pin it. Up to 3 pinned on phones.
- Pinned buttons show the extension's live icon.
- Popups open full screen, and their dropdowns work.

### <img src="docs/ftl/icons/tabs.svg" width="22" alt="" /> Tabs

- New tabs open next to the current one.
- Long press a second tab to select the whole range.
- **New tab at end**, jump to top and jump to bottom in the tab tray.
- Add a tab to home page favorites with **Pin to Home Screen**.
- Optional **+** button on the toolbar.

### <img src="docs/ftl/icons/bolt.svg" width="22" alt="" /> Background tabs

- Links opened in the background load right away.
- Blank pages reload by themselves.
- More tabs stay live. Idle unpinned tabs unload after 15 minutes.

### <img src="docs/ftl/icons/touch.svg" width="22" alt="" /> Long press menu

- Link and image menu centered on screen.
- Reorder or hide its actions.

### <img src="docs/ftl/icons/download.svg" width="22" alt="" /> Downloads

- Links for your chosen download manager open directly, without a prompt.

### <img src="docs/ftl/icons/palette.svg" width="22" alt="" /> Identity

- New lightning launcher icons and Firefox color themes.
- Own package, `com.blaze.ftl.gecko`, so it installs beside Clint Gecko.

> Upstream features such as the download manager, media capture, Grabber, profiles and website blocker are included.

---

## Mod Settings

Open **Menu → Mod Settings**. All are on by default.

| Switch | Effect |
|---|---|
| New tab next to current tab | Opens new tabs after the current one |
| Long press to select range | Range select in tab selection |
| Center long press menu | Centered, editable link and image menu |

---

## Install

Download the APK for your phone from [**Releases**](https://github.com/BlazeFTL/FTL-Gecko/releases/latest). Most phones need `arm64-v8a`.

---

## Build it yourself

Open [**Actions → Build Fork**](https://github.com/BlazeFTL/FTL-Gecko/actions/workflows/BuildFork.yml) and tap **Run workflow**.

| Option | Effect |
|---|---|
| `ref` | Upstream branch or tag |
| Make a release | Builds `arm64-v8a`, `armeabi-v7a`, `x86_64` and publishes them with a changelog |
| Bump version | `1.0.9` becomes `1.1.0` |
| Reduce APK size | R8, resource shrinking and Zopfli recompression |

APKs download directly, without a zip. All builds use the same signing key.

[**Clean Releases and Tags**](https://github.com/BlazeFTL/FTL-Gecko/actions/workflows/CleanReleases.yml) deletes every release and tag.

---

## <img src="docs/ftl/icons/build.svg" width="22" alt="" /> How it is built

```text
jhaiian/ClintGecko  →  patch.py + patch_files/  →  Gradle  →  FTL-Gecko APK
```

| Path | Purpose |
|---|---|
| `patch.py` | Edits upstream sources. Writes nothing if any patch fails to match |
| `patch_files/` | New Kotlin files added to upstream |
| `.github/workflows/BuildFork.yml` | Fetches upstream, patches, builds, releases |
| `.github/workflows/CleanReleases.yml` | Removes releases and tags |
| `version.txt` | Current version, written by the workflow |

---

## Credits and license

- Based on [**Clint Gecko**](https://github.com/jhaiian/ClintGecko) by [@jhaiian](https://github.com/jhaiian).
- Licensed under [GPLv3](LICENSE). Library credits are in [Attribution.md](Attribution.md).
- "Clint" and "Clint Gecko" names and branding belong to their author. FTL Gecko is an unofficial fork.

<div align="center">
<br/>
<sub>Maintained by <a href="https://github.com/BlazeFTL">BlazeFTL</a></sub>
</div>
