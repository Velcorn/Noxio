<p align="center"><img src="fastlane/metadata/android/en-US/images/icon.png" width="120" alt="Noxio icon"></p>
<h1 align="center"><b>Noxio</b></h1>
<h4 align="center">A simple, rational music player for Android, built for listening through the night.</h4>
<p align="center">
    <a href="https://github.com/Velcorn/Noxio/actions/workflows/ci.yml"><img src="https://github.com/Velcorn/Noxio/actions/workflows/ci.yml/badge.svg?branch=dev" alt="CI"></a>
    <a href="#tests"><img src="https://img.shields.io/endpoint?url=https%3A%2F%2Fraw.githubusercontent.com%2FVelcorn%2FNoxio%2Fbadges%2Fcoverage.json" alt="Coverage of Noxio code"></a>
    <a href="https://github.com/Velcorn/Noxio/releases"><img src="https://img.shields.io/github/v/release/Velcorn/Noxio?include_prereleases&label=release" alt="Latest release"></a>
    <img alt="Minimum SDK Version" src="https://img.shields.io/badge/API-24%2B-1450A8?style=flat">
    <img src="https://img.shields.io/badge/code%20style-ktfmt-7F52FF?style=flat" alt="ktfmt">
    <a href="LICENSE"><img src="https://img.shields.io/badge/license-GPL%20v3-2B6DBE.svg?style=flat" alt="GPL v3"></a>
</p>
<p align="center"><b><a href="https://github.com/Velcorn/Noxio/releases">Releases</a></b> · <a href="CHANGELOG.md">Changelog</a> · <a href="docs/GESTURES.md">Gestures</a> · <a href="ROADMAP.md">Roadmap</a></p>

> [!WARNING]
> **I'm not an Android developer.** Noxio is a personal project, written almost entirely with an AI assistant for my
> own use. The logic has unit tests; the screens are only checked by hand, on an emulator and my own phone. It is
> shared as is, with no promise of support.

## About

Noxio is a fork of [Auxio](https://github.com/OxygenCobalt/Auxio) by Alexander Capehart, a fast and reliable local
music player. The name merges **Auxio** with **Nocturne**: it started because a player to fall asleep to needs a sleep
timer. Noxio is **not** affiliated with the Auxio project, so please don't report its issues upstream.

**Noxio only changes your files when you ask it to:** when you edit a song's tags, after Android has asked for permission. What it works out, like listening stats, stays in its own database or in files you export.

## What's different from Auxio

Two of the additions are features Auxio
[has decided not to add](https://github.com/OxygenCobalt/Auxio/wiki/Why-Are-These-Features-Missing%3F): a **sleep
timer** and **tag editing**.

### Playback

- **Sleep timer:** hold play/pause. Three editable durations, shortest first; finish the last song, fade out, shake to restart. Can start by itself after your bedtime.
  The countdown shows in the play button and in a quiet notification with +10 min, Restart and Stop; it pauses with playback.
- **Queue:** the song that played is ready right after a restart, before the library has loaded. A swipe up on the player
  opens the queue, which can be searched, shuffled, cleared or saved as a playlist. Play next keeps its place when shuffle is turned off.
- **Pause for other sounds:** playback pauses for apps that don't ask Android for it, like voice messages in Element,
  and goes on afterwards (can be turned off).
- **Playback errors:** a toast names a song that cannot play; it is skipped, and playback stops if a whole queue pass fails.

### Listening stats

- **Listening stats:** top artists, albums and songs per week, month, year or all time, picked by week number, month or year,
  a closer look at each, and cards to share or save, opened from Settings. A named **Review** for a year or all time, with a listening clock and listening history charts.
- **Other apps** in Listening stats can count plays from Qobuz, Spotify, Tidal, Deezer, YouTube Music, Apple Music,
  Amazon Music and SoundCloud, with Android notification access.
- **Musicolet import:** weekly and monthly "Most played songs" files land in their week or month. Their days are only
  estimated, so they count for totals and weeks, not for days listened (their first and last play are marked with ≈).

### Library and files

- **Tag editing:** deliberately basic, for quick fixes on the phone: title, artists, album, album artists, track and
  date of one song at a time, from Song properties. Playlists follow the song when an edit changes its identity. For
  bigger jobs (many files, covers, lookups) use a real tag editor such as Picard or kid3.
- **Backup:** settings, listening history and playlists as `Noxio_Backup_YYYY-MM-DD_HH-MM-SS.zip`, daily, weekly
  or monthly, the last five kept. A backup with much less than your biggest one is not written on its own: you get a
  warning and confirm it. Restore shows what's inside first and applies the restored theme right away.
- **Playlists** can be searched and sorted, no song is added twice, and duplicates go in one tap.
- **Search:** the best matches come first, and the settings can be searched too.
- **Artist visibility:** Library settings can hide song-only artists or secondary album artists, crediting albums and songs to the first album artist.
- **Faster loading:** the library loads about 2.5 to 3 times faster than in Auxio (the name preparation was the
  bottleneck), with the same result.

### Layout and look

- **Look:** pure black theme, rounded UI, an optional wavy seek bar, a **Dracula** color scheme, accent names
  on long press, a switch that colors the whole app from the current song's cover during playback
  (Android 12+, any color scheme), and a minimal white outline icon next to the default one.
  Neither icon has a background layer, so shape-cutting launchers like Kvaesitso leave them whole.
- **One-handed layout:** icon-only tabs at the bottom with Settings as the last tab, the playing strip above
  them and a floating search button; no back or three-dot buttons, long presses and gestures instead (all in
  [docs/GESTURES.md](docs/GESTURES.md)).
- **Detail pages:** album and artist artwork and lists start at the top, the header is centered; long titles move
  to reveal the full name. An artist's picture can be one of their album covers (A to Z) instead of the collage.
- **Short and square screens:** a compact player, totals in the stats title row and a lower album
  header, so more fits on short screens. This and the keyboard mode did not work yet when tried on a Clicks Communicator.
- **Keyboard phones:** with a hardware keyboard (automatic, or on/off in Appearance) the screen loses its buttons,
  rows and tabs: type to search, Space plays, Ctrl plus a letter does the rest (Ctrl+H lists them). Without
  a keyboard the search row stays, so it can always be switched off.

### Settings and app

- **Shorter settings:** four screens (Appearance, Library, Playback, Backup), with little-used options removed;
  short lists and page titles at the bottom, fixed appearance defaults, hidden files excluded and manual refresh.
- **Explained settings:** an "i" in the header of the less obvious groups (ReplayGain, keyboard, library, backup)
  opens a short explanation.
- **Changelog:** every Noxio release can be read in the app, under About (bundled, so it works offline).
- **Credits:** About > Licenses lists Noxio, what it is built on and every library it ships, with the full license texts (bundled).
- **Languages:** English and German cover everything; Auxio's other translations stay, with Noxio's texts in English.
- **Package** `de.devfin.noxio`, so it installs next to Auxio. Releases come as a universal and a smaller ARM64 APK.

## Removed from Auxio

Noxio is built for one person's use, so it does one thing one way where Auxio offers a choice:

- **Settings with one sensible answer** are fixed instead of switchable: rounded UI, natural cover proportions,
  balanced artwork quality, no ReplayGain pre-amp, hidden files excluded, what plays when you tap a song, headset
  autoplay, pause on repeat, remembering pause, exit on close, intelligent sorting, the playback bar action and the
  sort of the home lists and an artist's songs (always by name; an artist's albums by name or date, an album by
  track or name, a playlist by name).
  Fewer switches means a settings screen you can read at a glance.
- **Automatic reloading** is off; Refresh and Rescan in Library settings load changes when you want them.
- **Multi-value separators** for all tags became one artist separator, which tag editing uses too.
- **Back and three-dot buttons** are gone for one-handed use: gestures go back, a long press opens a row's menu.
- **Genres** are left out: there is no Genres tab, and Song properties do not show them.

Everything else comes from Auxio: Media3 playback, gapless, ReplayGain from tags, rich tag support, playlists, Android Auto,
widgets, completely private and offline. Progress and device issues that need investigation are in
[ROADMAP.md](/ROADMAP.md).

## Screenshots

Black theme with colors from the current song on a Pixel 9 sized emulator, with an example library and a made up listening history.

<table>
<tr><td align="center" width="20%"><img src="docs/screenshots/08-sleep-timer.png" alt="Sleep timer"><br><sub>Sleep timer</sub></td><td align="center" width="20%"><img src="docs/screenshots/02-player.png" alt="Now playing"><br><sub>Now playing</sub></td><td align="center" width="20%"><img src="docs/screenshots/01-home.png" alt="Home"><br><sub>Home</sub></td><td align="center" width="20%"><img src="docs/screenshots/03-queue.png" alt="Queue"><br><sub>Queue</sub></td><td align="center" width="20%"><img src="docs/screenshots/04-album.png" alt="Album"><br><sub>Album</sub></td></tr>
<tr><td align="center" width="20%"><img src="docs/screenshots/19-cover-album.png" alt="Song colors: another album"><br><sub>Song colors: another album</sub></td><td align="center" width="20%"><img src="docs/screenshots/20-cover-player.png" alt="Song colors: player"><br><sub>Song colors: player</sub></td><td align="center" width="20%"><img src="docs/screenshots/16-color-schemes.png" alt="Color schemes"><br><sub>Color schemes</sub></td><td align="center" width="20%"><img src="docs/screenshots/17-dracula-home.png" alt="Dracula: home"><br><sub>Dracula: home</sub></td><td align="center" width="20%"><img src="docs/screenshots/18-dracula-player.png" alt="Dracula: player"><br><sub>Dracula: player</sub></td></tr>
<tr><td align="center" width="20%"><img src="docs/screenshots/10-search.png" alt="Search"><br><sub>Search</sub></td><td align="center" width="20%"><img src="docs/screenshots/09-backup.png" alt="Backup"><br><sub>Backup</sub></td><td align="center" width="20%"><img src="docs/screenshots/05-stats.png" alt="Stats"><br><sub>Stats</sub></td><td align="center" width="20%"><img src="docs/screenshots/06-stats-item.png" alt="Song stats"><br><sub>Song stats</sub></td><td align="center" width="20%"><img src="docs/screenshots/07-share-card.png" alt="Share card"><br><sub>Share card</sub></td></tr>
<tr><td align="center" width="20%"><img src="docs/screenshots/11-review-year-clock.png" alt="Yearly review: clock"><br><sub>Yearly review: clock</sub></td><td align="center" width="20%"><img src="docs/screenshots/12-review-year-summary.png" alt="Yearly review: summary"><br><sub>Yearly review: summary</sub></td><td align="center" width="20%"><img src="docs/screenshots/13-review-all-time.png" alt="All-time review"><br><sub>All-time review</sub></td><td align="center" width="20%"><img src="docs/screenshots/14-review-all-time-years.png" alt="All-time review: years"><br><sub>All-time review: years</sub></td><td align="center" width="20%"><img src="docs/screenshots/15-review-all-time-summary.png" alt="All-time review: summary"><br><sub>All-time review: summary</sub></td></tr>
</table>

## Install

[Download the APK from the latest release](https://github.com/Velcorn/Noxio/releases/latest): `arm64-v8a` is the
smaller download for current phones, the other one runs on every architecture.

Noxio has its own app ID and installs alongside Auxio.

## Building

Linux, macOS or WSL (not Windows) with JDK 21, NDK `28.2.13676358`, `cmake` and `ninja-build`. Clone with
`--recurse-submodules` (or run `git submodule update --init --recursive`), then:

```bash
./gradlew assembleDebug   # build
./gradlew installDebug    # install on a connected device or emulator
./gradlew app:assembleDebug -Pandroid.injected.build.abi=arm64-v8a   # faster, one architecture only
```

The code stays in the `org.oxycblt.auxio` package on purpose, so upstream changes merge with few conflicts.

## Tests

The logic Noxio adds has JVM unit tests (no device needed); `musikr` has its own. CI runs formatting, Android lint and
the tests on every push.

```bash
./gradlew coverageReport spotlessCheck app:lintDebug
python3 scripts/noxio_coverage.py build/reports/jacoco/coverageReport/coverageReport.xml noxio-code.txt
```

The coverage badge counts the Noxio files listed in `noxio-code.txt` (logic, not screens that only wire views
together). The number for all code, Auxio included, is published as `coverage-all.json`.

## Credits & License

Built on [Auxio](https://github.com/OxygenCobalt/Auxio) © Auxio Project and its dependencies, including Media3, taglib
and Material Components. Thanks to Alexander Capehart and all Auxio contributors.

Free Software under the [GNU General Public License v3.0](https://www.gnu.org/licenses/gpl-3.0.html) or later, like
Auxio. See [LICENSE](/LICENSE).
