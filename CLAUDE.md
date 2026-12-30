# Zürich departures

A phone app that answers one question in a glance: what can I catch from here, right now? It shows the three closest stops in Zürich (tram, bus, funicular, boat) on one screen.

Read `docs/SPEC.md` before writing code. Read `docs/DATA.md` before touching the API.

## What wins when things disagree
1. `docs/SPEC.md`
2. `reference/*.mjs` and its tests (the rules as code)
3. `design/screenshots/` and `design/prototype/` (the look)

## Rules that matter most
- Every line on one screen. Rows shrink to fit. No tabs, no "show more".
- The big number is always a departure the person can still walk to. Ones they would miss are grey and struck out, never the big number.
- Rows keep a fixed order. Never sort by time: people learn where their tram sits.
- Colour belongs to the lines. The app itself is black, white and grey, plus one red used only for delays.
- A black pill means "leave now" and nothing else.
- Never invent precision. The vehicle position is an estimate from stop times, and boats and funiculars have no live data at all.

## Checks
- `node --test` runs the reference tests. Keep them passing, or port them with the logic.
- Compare your screens with `design/screenshots/` at 390 × 844, using `fixtures/` with the clock fixed at 10:02:30.
- Do not port `design/prototype/render.js`. It only exists so the prototype opens without a build.
