// The board's rules, in plain JavaScript with no dependencies. docs/SPEC.md explains each one.
// Port this to your stack, or import it as it is. `node --test` checks it against real departures.

export const TYPE = { T: 'tram', B: 'bus', FUN: 'funicular', BAT: 'boat' };
const RANK = { tram: 0, bus: 2, funicular: 3, boat: 4 }; // merged rows rank 1: after trams, before buses
const NOUN = { tram: 'trams', bus: 'buses', funicular: 'funicular', boat: 'boats' };

export const LEAVE_NOW_SECONDS = 60;
export const CLOCK_AFTER_SECONDS = 3600;
export const SHOW_WITHIN_SECONDS = 3600;
export const LOOK_AHEAD_SECONDS = 10 * 3600; // only for the next departure when nothing leaves within the hour
export const MIN_ROW = 44; // the smallest comfortable tap
export const LARGE_ROW = 50; // what the large type needs

/** Straight-line metres to minutes on foot. 1.3 allows for corners, 75 m a minute is an unhurried walk. */
export const walkMinutes = (metres, pace = 1) => Math.max(1, Math.ceil(((metres * 1.3) / 75) * pace));

/** The API writes +0100 without a colon, which Safari's Date.parse rejects. */
export const seconds = (iso) => Date.parse(iso.replace(/([+-]\d\d)(\d\d)$/, '$1:$2')) / 1000;

export const clock = (s) => new Intl.DateTimeFormat('de-CH', { hour: '2-digit', minute: '2-digit', timeZone: 'Europe/Zurich' }).format(s * 1000);

/** API name to the short name on screen. */
export function shortName(raw, names) {
  if (names[raw]) return names[raw];
  const s = raw.replace(' (See)', '').replace(/ ZH(?=,|$)/, '');
  let m;
  if ((m = s.match(/^Zürich (.+), Bahnhof$/))) return 'Bahnhof ' + m[1];
  if ((m = s.match(/^Zürich,? ?(.+)$/))) return m[1];
  return s.replace(', ', ' ');
}

/** One stationboard response to a flat list of departures, delay included. */
export function departures(response, names) {
  return response.stationboard.filter((j) => TYPE[j.category]).map((j) => {
    const planned = seconds(j.stop.departure);
    const stops = (j.passList || []).map((p) => p.station.name);
    // A boat that ends where it starts is a round trip: name it after the stop in the middle.
    const loop = stops.length > 2 && stops[0] === stops.at(-1);
    return {
      line: j.number, type: TYPE[j.category], trip: j.trip?.id ?? null,
      terminal: loop ? shortName(stops[Math.floor(stops.length / 2)], names) + ' round trip' : shortName(j.to, names),
      stops: j.category === 'BAT' ? [] : stops.slice(1).map((n) => shortName(n, names)), // the ones still to come
      planned, late: j.stop.delay || 0, live: j.stop.delay !== null, at: planned + (j.stop.delay || 0) * 60,
    };
  });
}

const label = (d, now) => (d.at - now >= CLOCK_AFTER_SECONDS ? clock(d.at) : String(Math.floor((d.at - now) / 60)));

const ahead = (d, now, within) => d.at > now && d.at - now < within;
const reachable = (d, walk, now) => d.at - now >= walk * 60;

const shared = (a, b) => { const i = a.stops.findIndex((s, n) => s !== b.stops[n]); return i < 0 ? a.stops.length : i; };

/** Together for more than half of the shorter ride. Without stops to compare, the terminal has to do. */
const sameWay = (a, b) => (a.stops.length && b.stops.length ? shared(a, b) * 2 > Math.min(a.stops.length, b.stops.length) : a.terminal === b.terminal);
const order = (a, b) => (a < b ? -1 : a > b ? 1 : 0);

/** Longest first, each joins the one it stays with longest, or else the most frequent one. Time plays no part, so rows stay put. */
function join(parts, fits) {
  const out = [];
  for (const p of [...parts].sort((a, b) => b.lead.stops.length - a.lead.stops.length || order(a.key, b.key))) {
    const best = out.filter((w) => fits(w.lead, p.lead) && sameWay(w.lead, p.lead))
      .sort((a, b) => shared(b.lead, p.lead) - shared(a.lead, p.lead) || b.list.length - a.list.length)[0];
    if (best) best.list = [...best.list, ...p.list]; else out.push({ ...p });
  }
  return out;
}

/** Departures that share a row: first within each line, then across lines that end at the same terminal. lead goes furthest. */
export function ways(all) {
  const runs = new Map();
  for (const d of all) {
    const key = [d.line, d.terminal, d.stops.join('|')].join('>'), id = d.type + key;
    (runs.get(id) || runs.set(id, { lead: d, key, list: [] }).get(id)).list.push(d);
  }
  const lines = join([...runs.values()], (a, b) => a.line === b.line && a.type === b.type);
  return join(lines, (a, b) => a.terminal === b.terminal);
}

/** Departures going the same way from one stop become one row. Null when nothing can be reached. */
function toRow(way, list, walk, now) {
  const sorted = [...list].sort((a, b) => a.at - b.at);
  const ok = sorted.filter((d) => reachable(d, walk, now));
  const missed = sorted.filter((d) => !reachable(d, walk, now)).at(-1); // only the closest miss is shown
  if (!ok.length) return null;
  const [next, ...rest] = ok;
  const show = (d) => ({ line: d.line, text: label(d, now), late: d.late });
  const lines = [next.line, ...new Set(sorted.map((d) => d.line).filter((l) => l !== next.line))]; // next one on top
  return {
    way, terminal: next.terminal, lines, type: next.type,
    next: { ...show(next), leaveNow: next.at - now - walk * 60 < LEAVE_NOW_SECONDS, trip: next.trip },
    tooSoon: missed ? { line: missed.line, text: missed.at - now < 60 ? 'now' : label(missed, now) } : null,
    then: rest.slice(0, 2).map(show),
  };
}

/** Fixed order, so a line is always in the same place: never sort rows by time. */
function arrange(rows, routes) {
  const num = (r) => Math.min(...r.lines.map(Number));
  const rank = (r) => (r.lines.length > 1 ? 1 : RANK[r.type]);
  const byLine = (a, b) => rank(a) - rank(b) || (a.type === 'boat' ? 0 : num(a) - num(b));
  const single = new Map(), left = [], pairs = [];
  for (const r of rows) (r.lines.length > 1 || r.type === 'boat' ? left : single.get(r.lines[0]) || single.set(r.lines[0], []).get(r.lines[0])).push(r);
  for (const [line, rs] of single) {
    // The last stop on the known route, so a run beyond it or off it still counts as that direction.
    const route = routes[line] || [], place = ({ way: { lead } }) => [...lead.stops, lead.terminal].map((s) => route.indexOf(s)).filter((i) => i >= 0).at(-1) ?? 1e3;
    const byPlace = (a, b) => place(a) - place(b) || order(a.way.key, b.way.key);
    rs.sort((a, b) => b.way.list.length - a.way.list.length || byPlace(a, b)); // a rare run elsewhere must not push the usual two apart
    while (rs.length > 1) pairs.push(rs.splice(0, 2).sort(byPlace)); // the line's two directions, side by side
    left.push(...rs);
  }
  left.sort(byLine);
  while (left.length) pairs.push(left.splice(0, 2));
  const last = (p) => (p.some((r) => r.lines.length > 1) ? 1 : 0);
  return pairs.sort((a, b) => last(a) - last(b) || byLine(a[0], b[0])).flat();
}

/**
 * stops: closest first, [{ name, walk, response }]. now: epoch seconds.
 * Only the next hour counts. A line and terminal appear once, at the closest stop where they can be caught.
 * Further stops get a one-line note instead.
 */
export function buildBoard({ stops, now, names, routes }) {
  const seen = new Map();
  const board = stops.map(({ name, walk, response }) => {
    const own = new Map(), repeats = new Map();
    const all = departures(response, names), wayOf = new Map(ways(all).flatMap((w) => w.list.map((d) => [d, w])));
    const soon = all.filter((d) => ahead(d, now, SHOW_WITHIN_SECONDS)), keyOf = (d) => d.line + '>' + d.terminal;
    // Whatever goes the same way is settled here too, even if it only leaves later.
    for (const w of new Set(soon.filter((d) => reachable(d, walk, now)).map((d) => wayOf.get(d)))) for (const d of w.list) if (!seen.has(keyOf(d))) seen.set(keyOf(d), name);
    for (const d of soon) {
      const first = seen.get(keyOf(d)) ?? name; // not caught anywhere yet: it can still be the one just missed
      if (first !== name) { repeats.set(d.line, { at: first, type: d.type }); continue; }
      const w = wayOf.get(d);
      (own.get(w) || own.set(w, []).get(w)).push(d);
    }
    const rows = arrange([...own].map(([w, list]) => toRow(w, list, walk, now)).filter(Boolean), routes).map(({ way, ...row }) => row);
    for (const r of rows) r.lines.forEach((l) => repeats.delete(l));
    const at = [...new Set([...repeats.values()].map((r) => r.at))].join(' and '), types = [...new Set([...repeats.values()].map((r) => r.type))];
    const lines = [...repeats.keys()].sort((a, b) => a - b);
    const note = lines.length ? { lines, text: rows.length ? `closer at ${at}` : `Same ${types.length === 1 ? NOUN[types[0]] : 'lines'}, closer at ${at}` } : null;
    return { name, walk, rows, note };
  }).filter((s) => s.rows.length || s.note);
  if (board.some((s) => s.rows.length)) return board;
  for (const { name, walk, response } of stops) { // nothing within the hour: the next one from the closest stop
    const [next] = departures(response, names).filter((d) => ahead(d, now, LOOK_AHEAD_SECONDS) && reachable(d, walk, now)).sort((a, b) => a.at - b.at);
    if (next) return [{ name, walk, rows: [toRow(undefined, [next], walk, now)].map(({ way, ...row }) => row), note: null }];
  }
  return [];
}

/** Everything fits on one screen: rows shrink to suit, and go side by side only when full-width ones don't fit. height is the viewport in CSS px. */
export function layout(board, height, columns = 1) {
  const lines = board.reduce((n, s) => n + Math.ceil(s.rows.length / columns), 0);
  const strips = board.filter((s) => s.note && (columns === 1 || s.rows.length % 2 === 0)).length; // otherwise the note fills the empty half
  const fit = Math.floor((height - 134 - 33 * board.length - 42 * strips) / lines);
  if (columns === 1 && fit < MIN_ROW) return layout(board, height, 2);
  const rowHeight = Math.max(MIN_ROW, Math.min(columns === 2 ? 80 : 66, fit));
  return { columns, rowHeight, size: columns === 1 ? (rowHeight < LARGE_ROW ? 'compact' : 'large') : rowHeight < 56 ? 'dense' : 'roomy', scrolls: fit < MIN_ROW };
}

/**
 * candidates: /v1/locations?type=station results, closest first, each with its stationboard response.
 * Straight-line distance alone would offer the top of the Polybahn to someone standing at the bottom.
 */
export function selectStops(candidates, { now, names, count = 3, skipIfNothingNew = false }) {
  const chosen = [], shown = new Set();
  for (const c of candidates) {
    if (chosen.length === count) break;
    if (!c.id || !['tram', 'bus', 'cableway', 'ship'].includes(c.icon)) continue; // null icon: nothing running this season
    const list = departures(c.response, names).filter((d) => d.at > now);
    if (!list.some((d) => ahead(d, now, SHOW_WITHIN_SECONDS) && reachable(d, walkMinutes(c.distance), now))) continue;
    const leadsBack = (d) => d.type === 'funicular' && chosen.some((s) => shortName(s.name, names) === d.terminal || s.name === d.terminal);
    const onChosenLine = (d) => d.type === 'funicular' && [...shown].some((k) => k.startsWith(d.line + '>'));
    if (list.every((d) => onChosenLine(d) && leadsBack(d))) continue; // other end of a funicular you are already next to
    const keys = list.map((d) => d.line + '>' + d.terminal);
    if (skipIfNothingNew && keys.every((k) => shown.has(k))) continue;
    keys.forEach((k) => shown.add(k)); chosen.push(c);
  }
  return chosen;
}
