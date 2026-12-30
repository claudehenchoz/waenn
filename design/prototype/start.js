// Options in the address: ?place=lake|central|hill &theme=light|dark &open=LINE>TERMINAL[>soon] &bare=1 (phone only) &freeze=1 (clock stopped at 10:02:30)
const q = new URLSearchParams(location.search), phone = document.getElementById('phone'), screen_ = document.getElementById('screen').content;
if (q.has('bare') || innerWidth < 500) document.body.classList.add('bare');
let app;
function start(props) {
  if (app) clearInterval(app.iv);
  app = new Component(props);
  const draw = () => { const next = document.createElement('div'); next.id = 'phone'; build(screen_, app.renderVals(), next); morph(phone, next); };
  app.onChange = draw;
  if (!q.has('freeze')) app.componentDidMount();
  draw();
}
phone.addEventListener('click', (e) => { for (let n = e.target; n && n !== phone; n = n.parentNode) if (n.handler) return n.handler(); });
const el = (id) => document.getElementById(id);
const props = () => ({ place: el('c-place').value, theme: el('c-theme').value, pace: +el('c-pace').value });
el('c-place').value = q.get('place') || 'lake'; el('c-theme').value = q.get('theme') || 'light';
for (const id of ['c-place', 'c-theme', 'c-pace']) el(id).addEventListener('change', () => start(props()));
start({ ...props(), open: q.get('open') || '' });
