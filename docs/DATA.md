# Live data

Everything the app needs comes from one free API: `https://transport.opendata.ch/v1`. No key. Its docs (https://transport.opendata.ch/docs.html) say it can be called from any website. Everything marked **tested** was tried on 30 December 2026.

## The three calls

### 1. Stops nearby (tested)
```
/locations?x=47.3760&y=8.5452
```
- `x` is latitude, `y` is longitude.
- Closest first, with `distance` in metres.
- The first entry can be a street address with `id: null`. Use it for the place name and skip it as a stop. Adding `type=station` returns stops only.
- `icon` is `tram`, `bus`, `cableway`, `ship`, `train` or `null`. In winter, `null` turned up on boat piers with no service.

### 2. Departures at a stop (tested)
```
/stationboard?id=8588078&limit=60
  &fields[]=stationboard/category&fields[]=stationboard/number&fields[]=stationboard/to
  &fields[]=stationboard/trip&fields[]=stationboard/stop/departure&fields[]=stationboard/stop/delay
  &fields[]=stationboard/passList/station/name
```
- **Always send `fields[]`.** Without it, 60 departures at Central came to about 500 KB, because each one carries its whole route.
- `passList` is the stops still to come, starting with this one. It decides what shares a row, and it is the only way to recognise a boat's round trip. Names alone are cheap: 180 departures came to 5 to 9 KB compressed, against 2 to 3 KB without (8 stops, 1 January 2027).
- `category`: `T` tram, `B` bus, `FUN` funicular, `BAT` boat. Ignore the rest.
- `delay` is in whole minutes. `null` means no live data, which is not the same as on time. Funiculars and boats always had `null`.
- `trip.id` is what the live card needs.
- Boats have numbers like 3730. Show the ship drawing, not the number.

### 3. One vehicle's whole run (tested)
```
/trip?id=.ojp-91-15-E.1.TA.439.j27&date=2026-12-30
```
- `id` and `date` come from `trip` in the departures. Encode the id.
- Returns every stop, including the ones already passed, each with planned times, `delay` and predicted times in `prognosis`. That is enough to place the vehicle.
- For funiculars, `prognosis` is empty. Use the planned times.
- `trips` is empty if the trip doesn't run that day. The docs say replacement buses added at short notice are not found. Fall back to the countdown without a map.
- `fixtures/trip-tram-15.json` is a real one, trimmed.

To choose the three stops, ask for the departures of the closest five or six at the same time, then run `selectStops`.

## How often
The docs say live data refreshes every 30 seconds, and that an app repeating the same query every few seconds will be slowed down.
- Board: every 30 seconds while visible, and once when the app comes back to the front. Nothing in the background.
- Open card: its trip every 30 seconds.
- Tick the clock and the vehicle locally every second. No requests for that.
- Stops nearby: only after moving more than about 50 m.

That suits personal use. Before giving it to many people, put a small server in between that fetches each stop once every 30 seconds for everyone.

## Traps
- **Dates look like `2026-12-30T10:16:00+0100`,** without a colon in the offset. Safari may reject that. Use `seconds()` in `reference/board.mjs`.
- **`prognosis` at the first and last stop of a departure's `passList` can be nonsense:** an arrival after the departure, or a departure before the arrival. For the board use `departure` plus `delay`. For the card use `/trip`.
- **Don't get walking times from `/connections`.** Asked for the way to Central, 133 m away, it answered: walk 5 minutes to the next stop and take tram 6 back.
- **The API doesn't have the shape of the tracks for a trip.** `/trip` ignores `geometry=1`. Straight lines between stops, as in the design, are fine to start with. `/connections?geometry=1` does return real track shapes between two stops, if you want to prepare them ahead of time.
- **Late vehicles vanish.** A departure is left out once its *planned* time has passed, even if it is late and still to come. Tested: 6 were missing at 10 stops, one of them 6 minutes late. Send `&datetime=` 20 minutes back (`2026-12-30 14:31`, Zürich time), raise `limit` to match, and drop what has left by its expected time.
- **Cancelled trips:** `showCancelled=1` includes them, and `fields[]=stationboard/cancelled` marks them with `true`. Tested: Central had 5 at once on 30 December 2026. Their `delay` is `null`. Without the option they are left out.
- **Short names:** `data/names.json` has the exceptions, and `shortName()` does the rest. New terminals will show up. Check that they fit.

## Vehicle positions
The docs list no GPS positions, and Transitland's entry for the national live feed shows none either. The position is worked out from stop times, so describe it as "between two stops" and never as exact.

ZVV doesn't publish any either. Its website's own service has a `lastPos` for each trip, but that is calculated as well: over a minute, 9 buses sat exactly on the drawn line, moved evenly and waited at stops for the full minute. opentransportdata.swiss says vehicle positions "are not available on the platform".

## Why ZVV's website can show another delay
Compared over 440 departures at 5 stops: 79% the same, the rest one minute apart, in both directions. Both count in whole minutes and update at different moments. ZVV's service is not open for reuse: its legal notice asks for written permission.

## If this API isn't enough
The official source is opentransportdata.swiss, with a free key. Its journey planner (OJP 2.0) has a TypeScript kit, `ojp-sdk`, MIT licence, version 0.23.8 when checked. The key must stay on a server. Not tested here.

## Attribution
The API's docs ask for "Timetable data: opentransportdata.swiss".

## About the files here
- **`fixtures/lake.json`, `central.json`, `hill.json`:** real departures and delays, trimmed to the fields and rows the design uses. `now` is 10:02:30. Most were read just before 10:00. Kantonalbank, Hadlaubstrasse and tram 15's run were read about 20 minutes later, so their delays are from then. Two buses on line 161, at 10:59 and 11:29, continue its half-hour pattern and were not read from the API.
- **`fixtures/*.expected.json`:** what `buildBoard` and `layout` make of them. Checked against the prototype, row by row.
- **`fixtures/runs.json`:** the stops still to come from three stops, read for 4 January 2027, to test what shares a row. Line 8 to Zoo is put together from line 8 to Kirche Fluntern and line 6 from there.
- **`data/stops.json`:** `[latitude, longitude]`, from the API, for every stop on the lines listed here.
- **`data/routes.json`:** stops in order, for the lines in the design only. Lines 12, 32 and 72 have a colour but no route. Good for the grey network on the map. The network changes every December, so rebuild it from the timetable.
- **`data/water.json`:** lake and rivers, drawn by eye.
- **`data/lines.json`:** `networkMapColor` is from Wikipedia's line colour tables, not from VBZ itself.
