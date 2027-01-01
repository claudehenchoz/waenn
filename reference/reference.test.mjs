import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { buildBoard, departures, layout, seconds, selectStops, shortName, walkMinutes, ways } from './board.mjs';
import { locate } from './position.mjs';

const load = (f) => JSON.parse(readFileSync(new URL('../' + f, import.meta.url)));
const names = load('data/names.json'), routes = load('data/routes.json');

for (const place of ['lake', 'central', 'hill']) {
  test(`board: ${place} matches the design at 10:02:30`, () => {
    const f = load(`fixtures/${place}.json`), want = load(`fixtures/${place}.expected.json`);
    const board = buildBoard({ stops: f.stops, now: seconds(f.now), names, routes });
    assert.deepEqual(board, want.board);
    assert.deepEqual(layout(board, 844), want.layout);
  });
  test(`walking time: ${place}`, () => { for (const s of load(`fixtures/${place}.json`).stops) assert.equal(walkMinutes(s.metres), s.walk, s.name); });
}

test('a departure stops being reachable the second it is closer than the walk', () => {
  const f = load('fixtures/lake.json'), s = [f.stops[0]], row = (iso) => buildBoard({ stops: s, now: seconds(iso), names, routes })[0].rows.find((r) => r.terminal === 'Hirzenbach');
  assert.equal(row('2026-12-30T10:03:00+0100').next.text, '2'); // 10:05, exactly the 2 minute walk
  assert.equal(row('2026-12-30T10:03:00+0100').next.leaveNow, true);
  assert.equal(row('2026-12-30T10:03:01+0100').next.text, '8'); // now the 10:12
  assert.equal(row('2026-12-30T10:03:01+0100').tooSoon.text, '1');
});

const tram = (to, time, number = '8') => ({ category: 'T', number, to: 'Zürich, ' + to, stop: { departure: `2026-12-30T${time}:00+0100`, delay: null } });
const boardAt = (time, ...stops) => buildBoard({ stops: stops.map(([name, walk, ...stationboard]) => ({ name, walk, response: { stationboard } })), now: seconds(`2026-12-30T${time}+0100`), names, routes });

test('only the next hour is shown', () => {
  const [s] = boardAt('13:59:30', ['A', 4, tram('Zoo', '14:05'), tram('Zoo', '14:59'), tram('Zoo', '15:00'), tram('Depot', '17:57')]);
  assert.deepEqual(s.rows.map((r) => [r.terminal, r.next.text, r.then.map((t) => t.text)]), [['Zoo', '5', ['59']]]);
});

test('a closer stop where it comes too late, or too soon to catch, does not hide a line', () => {
  for (const time of ['17:57', '14:01']) {
    const b = boardAt('13:59:30', ['A', 4, tram('Zoo', '14:05'), tram('Depot', time)], ['B', 6, tram('Depot', '14:10')]);
    assert.deepEqual(b.map((s) => [s.name, s.rows.map((r) => r.terminal), s.note]), [['A', ['Zoo'], null], ['B', ['Depot'], null]]);
  }
});

test('with nothing in the next hour, the next departure from the closest stop is left', () => {
  const b = boardAt('01:00:30', ['A', 4, tram('Zoo', '01:02'), tram('Zoo', '05:10'), tram('Depot', '05:05')], ['B', 6, tram('Zoo', '05:00')]);
  assert.deepEqual(b.map((s) => [s.name, s.rows.map((r) => [r.terminal, r.next.text, r.then])]), [['A', [['Depot', '05:05', []]]]]);
});

// Real runs from the API, 4 January 2027. Each is [line, terminal, stops after this one].
const RUNS = load('fixtures/runs.json');
const group = (stop) => ways(departures({ stationboard: RUNS[stop].map(([number, to, ...via], i) => ({ category: 'T', number, to, passList: [stop, ...via].map((name) => ({ station: { name } })), stop: { departure: `2027-01-04T17:${10 + i}:00+0100`, delay: null } })) }, names))
  .map((w) => w.list.map((d) => d.line + ' ' + d.terminal).sort()).sort();

test('departures share a row when they go the same way', () => {
  assert.deepEqual(group('Bäckeranlage'), [['31 Hermetschloo'], ['31 Kienastenwies'], ['8 Hardturm'], ['8 Kirche Fluntern', '8 Langmauerstrasse', '8 Zoo'], ['8 Wollishoferplatz']]);
  assert.deepEqual(group('Kalkbreite'), [['2 Klusplatz'], ['2 Schlieren Geissweid'], ['3 Albisrieden'], ['3 Klusplatz']]);
  assert.deepEqual(group('Bellevue'), [['11 Tiefenbrunnen', '15 Tiefenbrunnen'], ['4 Rehalp', '5 Rehalp', '5 Bahnhof Stadelhofen'].sort(), ['5 Albisgütli', '5 Laubegg'], ['5 Wollishoferplatz']].sort());
});

test('full-width rows whenever they fit', () => {
  const board = (...rows) => rows.map((n, i) => ({ rows: Array(n).fill({}), note: i === 2 ? {} : null }));
  assert.deepEqual(layout(board(4, 6, 0), 844), { columns: 1, rowHeight: 56, size: 'large', scrolls: false });
  assert.deepEqual(layout(board(6, 6, 0), 844), { columns: 1, rowHeight: 47, size: 'compact', scrolls: false });
  assert.equal(layout(board(7, 6, 0), 844).columns, 2);
  assert.equal(layout(board(4, 5, 0), 640).columns, 2);
});

test('the top of the Polybahn is not offered to someone at the bottom', () => {
  const at = (to, category, number, m) => ({ category, number, to, stop: { departure: `2026-12-30T10:${m}:00+0100`, delay: null } });
  const boards = { 8503499: [at('Zürich Polyterrasse', 'FUN', '24', '05')], 8503500: [at('Zürich Central (Polybahn)', 'FUN', '24', '05')] };
  const candidates = load('fixtures/locations-zaehringerplatz.json').stations.map((s) => ({ ...s, response: { stationboard: boards[s.id] || [at('Zürich, Test ' + s.id, 'T', '4', '10')] } }));
  const got = selectStops(candidates, { now: seconds('2026-12-30T10:02:30+0100'), names }).map((s) => shortName(s.name, names));
  assert.deepEqual(got, ['Polybahn', 'Central', 'ETH/Unispital']);
});

test('vehicle position along a real tram 15', () => {
  const trip = load('fixtures/trip-tram-15.json').trips[0], where = (t) => locate(trip, '8588078', seconds(`2026-12-30T${t}+0100`), names);
  assert.equal(where('10:06:30').text, 'Waiting at Bucheggplatz, about to leave');
  assert.deepEqual([where('10:12:30').text, where('10:12:30').stopsBefore], ['At Ottikerstrasse', 3]);
  assert.deepEqual([where('10:15:30').text, where('10:15:30').progress, where('10:15:30').stopsBefore], ['Between Haldenegg and Central', 0.5, 0]);
  assert.equal(where('10:16:20').text, 'At your stop');
  assert.equal(where('10:17:00').state, 'gone');
});
