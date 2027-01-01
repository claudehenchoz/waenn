# Wänn

**What can I catch from here, right now?** Wänn (Zürich German for "when") is an Android app that answers this at a glance. Open it, and you see the trams, buses, boats and funiculars leaving from the three stops closest to you in Zürich.

**[Download the app](https://github.com/claudehenchoz/waenn/releases/latest)** · Android 10 or later · free, no ads, no account

<p>
  <img src="docs/images/board.png" width="320" alt="The board in the Bäckeranlage park: departures from the stops Bäckeranlage, Helvetiaplatz and Militär-/Langstrasse, each with its walking time">
  &nbsp;
  <img src="docs/images/vehicle.png" width="320" alt="The card for tram 8 to Hardturm: a countdown of 11:03, 'Leave in 9 min', and a map showing the tram between Bürkliplatz and Rentenanstalt, 6 stops away">
</p>

## You're in the park, and want to go home
You're sitting in the middle of the Bäckeranlage. Which stop do you walk to, and when do you have to get up?

**Open the app** (left). There's nothing to type.
- The three closest stops are listed with the time it takes to walk there.
- The big number is the minutes until the next one **you can still reach on foot**. Any you would miss are never the big number: the last one you'd just miss is small, grey and struck out.
- A black box means **leave now**. Here, you'd have to get up for bus 31 to Kienastenwies.
- A red `+3` means 3 minutes late. The countdown already includes it.
- Each line keeps its place in the list, so you soon know where to look for yours.

**Tap a line** (right) to see where the vehicle is.
- Tram 8 to Hardturm is 6 stops away, and you can stay seated for another 9 minutes.
- The two bars at the bottom show the race to the stop: the tram's way and yours.
- The buttons at the very bottom switch to the vehicles after it.

## Good to know
- **Installing:** open the downloaded `.apk` on your phone. Android asks once whether you allow apps from your browser. To update, install the newer version over the old one.
- **Vehicle positions are estimates.** They are worked out from the stop times and delays, because no public source has the real ones. Boats and funiculars have no live data at all, so they always show the timetable.
- **Walking times are estimates too,** from the straight-line distance. Allow more uphill.
- **Without a connection** you see the last departures, with a note of how old they are.
- **Without your location** you can search for a stop instead.
- **Light or dark:** the app follows your phone. To choose one yourself, tap the cog at the top.
- **Privacy:** your location, to about 10 metres, and the stops you search for go to [transport.opendata.ch](https://transport.opendata.ch), which supplies the departures. Wänn itself collects nothing.
- Wänn is only for the city of Zürich, and in English. It is not an official app of VBZ or ZVV.

Timetable data: [opentransportdata.swiss](https://opentransportdata.swiss)

---

# For developers

## Build
You need JDK 21 and the Android SDK (platform 36).

```bash
git clone https://github.com/claudehenchoz/waenn.git
cd waenn
./gradlew installDebug       # build it and install it on a connected phone
```

- `./gradlew assembleRelease` builds the small, fast version. Without the signing key the `.apk` is unsigned, and phones refuse it.
- A debug build is signed with another key, so uninstall the released app first.

## Test
```bash
./gradlew testDebugUnitTest  # the app
node --test                  # the reference rules
```

The app's tests check the rules against real departures in `fixtures/`, and compare each screen with the design. The drawings and their differences land in `app/build/look`.

## Release
1. Raise `waenn.version` in `gradle.properties` and commit.
2. Tag that commit and push both, for example: `git tag v0.1.2 && git push origin main v0.1.2`

GitHub then runs the tests, builds and signs the `.apk`, and attaches it to a new release.

The release notes are written from the commits since the last tag: `feat:` goes under New, `fix:` under Fixed, and the rest is left out. So write those subjects for users. To see the notes first, run `tools/release-notes.sh 0.1.2`.

To try the build without releasing, use "Run workflow" on the Actions page.

**The signing key.** A phone only accepts an update signed with the same key as the installed app. The key is `keystore/waenn-release.jks`, its password is in `keystore.properties`, and neither is in git. If they are lost, everyone has to uninstall before they can install a newer version, so keep a copy in a password manager. GitHub needs them once, as secrets:

```bash
base64 -w0 keystore/waenn-release.jks | gh secret set KEYSTORE_BASE64
gh secret set KEYSTORE_PROPERTIES < keystore.properties
```

The release stops if the `.apk` is not signed with that key.

## Once a year
The timetable changes every December. `node tools/stations.mjs` rebuilds the list of stops. `data/routes.json` needs updating by hand.

## How it works
The app follows `docs/SPEC.md`. Read that first, then `docs/DATA.md` before touching the API.

### Why it starts fast
- No libraries at all: plain Android views that draw themselves.
- The last board is a small file, read before the first frame. It is used if under 2 minutes old, or when offline.
- `data/` is compiled into the app as text, so no JSON is parsed at the start.
- All stops are in the app, so departures are requested while the API is still working out what is nearby.
- The board is worked out again only when a minute turns on it, and only rows that changed are redrawn.

### What's inside

| Folder | What it is |
|---|---|
| `app/` | The Android app |
| `docs/SPEC.md` | What to build: rules, measurements, states, and a checklist for "done" |
| `docs/DATA.md` | The live timetable API, with the exact calls and the traps found while testing it |
| `design/prototype/` | The working design. Open `index.html` in any browser, no install needed |
| `design/screenshots/` | Every state at double resolution |
| `design/tokens.css` | Colours, corner sizes and the font |
| `design/plates-and-states.html` | Every line plate and row state on one sheet |
| `data/` | Line colours, short names, stop positions, routes, and a rough lake and river outline |
| `fixtures/` | Real departures from 30 December 2026, with the board each one should produce |
| `reference/` | The rules as small, tested JavaScript. Run `node --test` |

## Licence
Copyright (C) 2026 Claude Henchoz

Wänn is free software: you can redistribute it and/or modify it under the terms of the GNU General Public License as published by the Free Software Foundation, either version 3 of the License, or (at your option) any later version. It comes without any warranty. See [LICENSE](LICENSE).

`SPDX-License-Identifier: GPL-3.0-or-later`

The Archivo font is not covered by this: it has its own licence, the SIL Open Font License, in `app/src/main/assets/archivo-license.txt`.
