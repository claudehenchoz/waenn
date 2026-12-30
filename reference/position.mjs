// Where a vehicle is now, worked out from /v1/trip. There is no public GPS feed for VBZ, so this is an estimate.
import { seconds, shortName } from './board.mjs';

const time = (stop, what) => { const t = stop.prognosis?.[what] || stop[what]; return t ? seconds(t) : null; };

/** trip: one entry of the response's trips. stopId: the stop you are walking to. now: epoch seconds. */
export function locate(trip, stopId, now, names = {}) {
  const all = trip.passList.map((p) => ({
    id: p.station.id, name: shortName(p.station.name, names), lat: p.station.coordinate.x, lon: p.station.coordinate.y,
    arrive: time(p, 'arrival') ?? time(p, 'departure'), leave: time(p, 'departure') ?? time(p, 'arrival'),
  }));
  const mine = all.findIndex((s) => s.id === stopId), due = all[mine].leave, before = (i) => Math.max(0, mine - i);
  const at = (s) => ({ lat: s.lat, lon: s.lon });
  if (now >= due) return { state: 'gone', ...at(all[mine]), stopsBefore: 0, text: 'Just left' };
  if (now < all[0].leave) {
    if (mine === 0) return { state: 'waiting', ...at(all[0]), stopsBefore: 0, text: 'Starts here' };
    const min = Math.floor((all[0].leave - now) / 60);
    return { state: 'waiting', ...at(all[0]), stopsBefore: before(0), text: `Waiting at ${all[0].name}, ${min ? `leaves in ${min} min` : 'about to leave'}` };
  }
  for (let i = mine; i > 0; i--) {
    const to = all[i], from = all[i - 1];
    if (now >= to.arrive) return { state: 'stopped', ...at(to), stopsBefore: before(i), text: i === mine ? 'At your stop' : `At ${to.name}` };
    if (now >= from.leave) {
      const p = Math.min(1, (now - from.leave) / Math.max(1, to.arrive - from.leave));
      return { state: 'moving', lat: from.lat + (to.lat - from.lat) * p, lon: from.lon + (to.lon - from.lon) * p, progress: p, stopsBefore: before(i), text: `Between ${from.name} and ${to.name}` };
    }
  }
  return { state: 'stopped', ...at(all[0]), stopsBefore: before(0), text: `At ${all[0].name}` };
}
