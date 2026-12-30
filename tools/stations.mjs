// Rebuilds data/stations.json: every stop around the lines we know, from the timetable API. Run it after the
// timetable change in December: node tools/stations.mjs. Slow on purpose, one request a second, about six minutes.
import { readFileSync, writeFileSync } from 'node:fs';
const file = (n) => new URL('../data/' + n, import.meta.url), all = new Map();
for (const [name, [x, y]] of Object.entries(JSON.parse(readFileSync(file('stops.json'))))) {
  const r = await fetch(`https://transport.opendata.ch/v1/locations?x=${x}&y=${y}&type=station`);
  if (!r.ok) throw new Error(`${name}: HTTP ${r.status}`);
  for (const s of (await r.json()).stations) if (s.id) all.set(s.id, { id: s.id, name: s.name, x: s.coordinate.x, y: s.coordinate.y, icon: s.icon });
  await new Promise((done) => setTimeout(done, 1000));
}
const rows = [...all.values()].sort((a, b) => (a.id < b.id ? -1 : 1)).map((s) => ' ' + JSON.stringify(s));
writeFileSync(file('stations.json'), '[\n' + rows.join(',\n') + '\n]\n');
console.log(all.size, 'stops');
