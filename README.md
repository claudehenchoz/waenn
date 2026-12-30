# Wänn

An Android app that shows what you can catch from here, right now. The app is in `app/`; it follows `docs/SPEC.md`.

- **Install:** take the `.apk` from the newest GitHub release (Android 10 or later).
- **Build:** `./gradlew assembleRelease` with JDK 21 and the Android SDK. Without the signing key it builds an unsigned `.apk`, which phones refuse.
- **Test:** `./gradlew testDebugUnitTest` checks the rules against `fixtures/`, and draws every design screenshot at 390 × 844. The images and their differences land in `app/build/look`. `node --test` still runs the reference.
- **After the timetable change in December:** `node tools/stations.mjs` rebuilds the list of stops, and `data/routes.json` needs updating too.

## Releasing
1. Raise `waenn.version` in `gradle.properties` and commit.
2. Tag that commit and push the tag: `git tag v0.1.1 && git push origin main v0.1.1`

GitHub then runs the tests, builds and signs the `.apk`, and attaches it to a new release. To try the build without releasing, use "Run workflow" on the Actions page.

**The signing key.** A phone only accepts an update signed with the same key as the installed app. The key is `keystore/waenn-release.jks`, its password is in `keystore.properties`, and neither is in git. If they are lost, everyone has to uninstall before they can install a newer version, so keep a copy in a password manager. GitHub needs them once, as secrets:

```bash
base64 -w0 keystore/waenn-release.jks | gh secret set KEYSTORE_BASE64
gh secret set KEYSTORE_PROPERTIES < keystore.properties
```

The release stops if the `.apk` is not signed with that key.

## Why it starts fast
- No libraries at all: plain Android views that draw themselves.
- The last board is a small file, read before the first frame. It is used if under 2 minutes old, or when offline.
- `data/` is compiled into the app as text, so no JSON is parsed at the start.
- All stops are in the app, so departures are requested while the API is still working out what is nearby.
- The board is worked out again only when a minute turns on it, and only rows that changed are redrawn.

## What's inside

| Folder | What it is |
|---|---|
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
