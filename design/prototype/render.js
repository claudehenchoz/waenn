// A tiny template renderer so the prototype runs without a build step. Do not port this: use your framework.
class DCLogic {
  constructor(props) { this.props = props; }
  setState(u) { this.state = Object.assign({}, this.state, typeof u === 'function' ? u(this.state) : u); this.onChange?.(); }
}
const read = (path, scope) => path === 'true' ? true : path === 'false' ? false : path.split('.').reduce((o, k) => (o == null ? undefined : o[k]), scope);
const fill = (text, scope) => {
  const whole = text.match(/^\{\{\s*([^}]+?)\s*\}\}$/);
  return whole ? read(whole[1], scope) : text.replace(/\{\{\s*([^}]+?)\s*\}\}/g, (_, p) => read(p, scope) ?? '');
};
function build(from, scope, into) {
  for (const n of from.childNodes) {
    if (n.nodeType === 3) { if (n.data.trim()) into.append(String(fill(n.data, scope) ?? '')); continue; }
    if (n.nodeType !== 1) continue;
    if (n.localName === 'sc-if') { if (fill(n.getAttribute('value'), scope)) build(n, scope, into); continue; }
    if (n.localName === 'sc-for') { for (const item of fill(n.getAttribute('list'), scope) || []) build(n, { ...scope, [n.getAttribute('as')]: item }, into); continue; }
    const el = document.createElementNS(n.namespaceURI, n.localName);
    for (const a of n.attributes) {
      if (a.name.startsWith('hint-')) continue;
      const v = fill(a.value, scope);
      if (a.name === 'onclick') el.handler = v; else if (v != null) el.setAttribute(a.name, v);
    }
    build(n, scope, el); into.append(el);
  }
  return into;
}
function morph(a, b) {
  if (a.nodeType !== b.nodeType || a.nodeName !== b.nodeName) return a.replaceWith(b);
  if (a.nodeType === 3) { if (a.data !== b.data) a.data = b.data; return; }
  for (const { name } of [...a.attributes]) if (!b.hasAttribute(name)) a.removeAttribute(name);
  for (const { name, value } of b.attributes) if (a.getAttribute(name) !== value) a.setAttribute(name, value);
  a.handler = b.handler;
  const x = [...a.childNodes], y = [...b.childNodes];
  y.forEach((n, i) => (x[i] ? morph(x[i], n) : a.append(n)));
  x.slice(y.length).forEach((n) => n.remove());
}
