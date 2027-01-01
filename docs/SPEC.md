# Zürich departures: build spec

## Platform
An Android app for phones, no backend. The timetable API can be called.

## What it has to do
These are the owner's requirements. Everything else serves them.
1. Show the closest three stops.
2. Show, in minutes, when each line goes next. Focus on the ones that can be reached on foot, and show the ones that are too soon as inactive.
3. Show delays.
4. Show everything on one screen.
5. Group departures going the same way, with the next time and the two after it.
6. Look polished.
7. Make lines easy to recognise by their colours.
8. Tap any connection to see where the vehicle is, on a card that updates live.

## The board
Screenshots 01 to 04. The row states are drawn in 11.

### Which stops
Code: `selectStops` in `reference/board.mjs`.
- Ask for nearby stops, closest first. Keep tram, bus, funicular and boat stops. Skip trains.
- Skip a stop with nothing to catch in the next 60 minutes, such as a summer-only boat pier.
- Skip the far end of a funicular the person is already next to.
- Take the first three.

**Decision for the owner:** a third stop often has the same lines as a closer one, and then shows only a one-line note (Kantonalbank in screenshot 01). `skipIfNothingNew: true` passes over such stops and takes the next one with something to add. The default is `false`, the literal "closest three".

### Walking time
Straight-line metres × 1.3 ÷ 75 m per minute, rounded up, at least 1. Keep it behind one function.

This is weak on Zürich's hills. From Zähringerplatz, ETH/Universitätsspital is 269 m away in a straight line, but uphill. A pedestrian router that knows slopes would fix it and is the first upgrade to make. Do not use the timetable API's `/connections` for this (see DATA.md).

### Rows
Code: `buildBoard`. For each stop:
- **One row per way.** Departures share a row when they make the same stops from here for more than half of the shorter ride, and are either
  - the same line (8 to Kirche Fluntern and 8 to Zoo), or
  - different lines to the same terminal (6 and 10 to Bahnhofplatz/HB). Their plates stack, with the one that comes next on top. From Kalkbreite, 2 and 3 to Klusplatz part after two stops, so each has its own row.
- **The name on a row** is where the big number ends, as on the front of the vehicle. The ones after it can end elsewhere on the same way: the card says where for each.
- Without a list of stops, the same terminal counts as the same way. Boats always go by terminal.
- **Only the next 60 minutes.** Leave out anything later, also from the "then" times and the card's choices. A terminal with nothing to catch in that time has no row, such as a tram's odd last run to the depot. If that leaves the whole board empty, see "Nothing nearby" below.
- **Each line and terminal appears once,** at the closest stop where it can be caught. A further stop shows those lines as small plates with "closer at Central". If it has nothing else: "Same trams, closer at Bürkliplatz".
- **Reachable** means leaving in at least the walking time, counted in seconds, delay included.
- **Big number:** the first reachable departure.
- **Then:** the next two reachable ones.
- **Too soon:** the latest departure that can't be reached any more, as a grey struck-out chip in front of the "then" times. Under a minute it reads "now". Show only one.
- **Leave now:** when less than 60 seconds remain after the walk, the big number turns into a black pill with a walking figure.
- **Late:** a red `+2` left of the big number, and next to a "then" time that is late. All minutes already include the delay. Show nothing when on time.
- **Minutes** are rounded down and followed by ’ on the big number only. From 60 minutes on, show the clock time (11:20). That only happens when nothing leaves sooner.

### Order
Fixed, so a line is always in the same place.
- A line's two directions sit side by side. `data/routes.json` lists each route from its left terminal to its right one. A run that goes further or turns off counts by its last stop on that route. With more than two ways, the two most frequent come first.
- Rows go by line number: trams, buses, funiculars. Boats go by time, since there are few.
- A line with only one row pairs up with the next one like it. A merged row goes last, together with whatever it is paired with.

### Fitting on one screen
Code: `layout`.
- One column whenever its rows can be at least 44 px high: full-width rows look cleaner. Two columns only when they can't.
- Row height = (screen height − 134 − 33 per stop − 42 per full-width note) ÷ lines of rows, rounded down. At most 66 px in one column or 80 px in two.
- With two columns, a note fills the empty half beside an odd last row. Otherwise it is a full-width strip.
- Never go below 44 px, the smallest comfortable tap. If that doesn't fit, which happens at Central on a small phone, let the page scroll. Never hide a line.

| | One column, large | One column, compact | Two columns, roomy | Two columns, dense |
|---|---|---|---|---|
| Row height | 50 to 66 | 44 to 49 | 56 to 80 | 44 to 55 |
| Plate | 38 | 36 | 36 | 28 |
| Terminal | 19 | 15, one line | 15, wraps | 13.5, one line |
| Then, late | 15.5 | 14.5 | 14.5 | 13 |
| Big number | 38 | 32 | 32 | 26 |
| Clock time as big number | 26 | 22 | 22 | 18 |

### Measurements
At 390 px wide. Columns stretch on wider phones and sizes stay the same.
- Screen: 10 px at the sides, 40 px top and 22 px bottom. Use the real safe areas instead where they are larger. 8 px between blocks.
- Header: 44 px high. Location arrow, place name and clock, all 18 px bold.
- Stop card: radius 14, header 32 px, name 15 px bold, walking time 14 px semibold. 1 px hairlines between cells.
- Cell: 11 px left, 9 px right, 9 px between parts.
- Long terminal names narrow with the font's width axis, down to 62%, before they are cut. Text is weight 600, numbers 700, always tabular figures.

### Header
The place name is the street, from the first address in the nearby-stops response, without the house number. In version 1, tapping it finds the location again. The prototype cycles through three demo places instead, and the small arrow suggests a list. Leave the arrow out until there is a place picker.

A cog left of the clock opens the settings.

## Settings
A card like the live card, with the same ways to close it. Two things are on it:
- **Appearance:** System, Light or Dark. It applies at once, with the card still open, and is kept for the next start. System is the default. The chosen one has an outline, like the departures on the live card.
- **About Wänn,** with the attribution.

## The live card
Screenshots 05 to 10. It opens over the board when a row is tapped, and follows the vehicle behind the big number. From top to bottom:

1. **Plate, terminal, stop, close button.**
2. **Countdown** to departure, `7:26`, ticking every second. From 60 minutes on, the clock time.
   Under it: planned time struck out and expected time when late, otherwise just the time, then "1 min late", "on time", or "as scheduled" when there is no live data.
   On the right, one of:
   - "Leave in 5 min", from 1 minute to spare. "Leave at 11:17" from 60 minutes.
   - "Leave now" in the black pill, under 1 minute to spare.
   - "Too soon", grey and struck out, with "You need 6 min" above it.
3. **Map.** Always shows the vehicle, the stop and the person, and zooms in as the vehicle gets closer. The stretch still to travel is solid, the rest of the route faint. The other lines are thin grey, which is enough to orient by. Label the person's stop, "You", and any stops that have room.
4. **Where it is, in words:** "Between Haldenbach and ETH/Unispital", with "4 stops before yours" on the right. For boats and funiculars, "From the timetable".
5. **Two lanes on the same time scale,** the vehicle above, the person below, both ending at the same line, the stop. If the person's dot is closer to the line, they make it. Scale: the longer of the two, at least 5 minutes, plus 8%.
6. **Up to three departures to follow:** the one just missed, struck out, and the next ones. Tapping one switches the card to that vehicle. With merged lines each has its own plate. If they don't all end at the same terminal, each says where it ends.

Position: `locate` in `reference/position.mjs`. It moves in a straight line between stops, by time. Slide to each new position over a second, and hold still rather than move backwards when an update puts the vehicle further back.

When the followed vehicle leaves, show "Just left" for a few seconds, then follow the next one.

Sheet: radius 26, padding 14 / 12 / 24, 12 px between parts. Plate 48. Countdown 54 px. Map 226 px high, radius 16. Lanes 84 px. Choices 46 px high, radius 12, the chosen one with a 2.5 px outline. It slides up 64 px in 280 ms. It closes with the button, a tap on the dimmed board, a swipe down or Escape.

## Look
- `design/tokens.css` has the colours for light and dark. Follow the phone's setting, unless the person chose one in the settings.
- `data/lines.json` has a plate and text colour per line. They are based on the VBZ network map, and lines 2, 3, 5, 7, 10, 11, 14 and 15 are adjusted so the digits stay readable. A line that isn't listed uses the default for its type.
- **Shape shows the type:** tram square, bus round, funicular slanted, boat like a hull with a ship drawn on it. Colour alone is not enough, since several lines share one.
- **On the map:** by day, pale lines (13, 33, 46) get a thin dark outline. At night, dark lines are drawn lighter. The plate itself never changes.
- Font: Archivo, included. It needs its width axis.

## Accessibility
- Every row is a button that reads as a sentence: "Tram 9 to Heuried, in 7 minutes, 1 minute late, leave now".
- Don't announce every tick. Announce a change in "leave now" or "too soon" on the open card, politely.
- The card takes focus when it opens and gives it back when it closes.
- Reduced motion: no slide, no pulse, and the vehicle jumps to each new position.
- Text contrast is at least 4.5 to 1. Keep it there.

## Not drawn yet
The design doesn't cover these. Build them plainly in the same style, and show the owner.
- **First load:** the three cards with grey placeholder rows. After that, open with the last board straight away while new data loads, as long as it is under 2 minutes old.
- **No location:** say why it's needed, with a button to allow it and a search field for a stop.
- **Offline, or the API is down:** keep counting down from the last data. After 90 seconds without an update, show "Updated 2 min ago" in the header. After 5 minutes, stop showing minutes and show clock times.
- **Nothing nearby,** or night with nothing running: the next departure from the closest stop, as a clock time, up to 10 hours ahead.
- **Cancelled:** see DATA.md. Leave it off the board. If it happens to the vehicle on the open card, say so and offer the next one.
- **Attribution:** the data's terms ask for "Timetable data: opentransportdata.swiss". It needs a place that is easy to find, for example a small "About" screen.

## Done when
- [ ] The three fixtures give the three expected boards.
- [ ] Boards match screenshots 01 to 04, and cards 05 to 10, at 390 × 844.
- [ ] The Central board needs no scrolling at 390 × 844.
- [ ] A departure switches from big number to struck out the second it can't be reached.
- [ ] No row changes place while the clock runs, except boats.
- [ ] A cold start with location allowed shows real departures in under 2 seconds on 4G.
- [ ] The open card moves the vehicle without a tap, and never backwards.
- [ ] Works offline as described, in light and dark, with a screen reader.

## Where the design and these rules differ
- Screenshot 01 and the prototype still show departures more than 60 minutes away: the 11:20 boat to Horgen, and some "then" times. The rule above leaves them out, and so does `fixtures/lake.expected.json`.
- The Central screens show Bahnhofquai/HB as the third stop. By the rule above it would be ETH/Universitätsspital. Keep the fixture as it is: it tests the busiest case.
- Bus 165 to Rüschlikon and the funicular note at Seilbahn Rigiblick were left out of the design and the fixtures. With live data they will appear.

## Before publishing it
This is not an official VBZ or ZVV app. Don't use their logos, or a name or icon that suggests it is.
