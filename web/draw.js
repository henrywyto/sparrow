// The win/loss graph, and the shared picture and PDF. Follows Graph.kt and ShareImage.kt in the Android app.
import * as c from './core.js';
const LIGHT = ['#257de0', '#f47230', '#00b894', '#f2a600', '#ee7fac', '#008a17'], DARK = ['#338ced', '#e76624', '#00a888', '#d28e05', '#e24d8b', '#0aac23'];
export const slotColour = (slot, dark) => (dark ? DARK : LIGHT)[slot];
const SANS = 'system-ui,-apple-system,"Segoe UI",Roboto,"Noto Sans","PingFang HK","PingFang TC","Microsoft JhengHei","Noto Sans CJK TC","Noto Sans TC",sans-serif';
function clip(x, s, max) { if (x.measureText(s).width <= max) return s; const a = [...s]; while (a.length && x.measureText(a.join('') + '…').width > max) a.pop(); return a.join('') + '…'; }

export function drawGraph(x, w, h, u, d, k, money, pick = null) {
  x.font = 11.5 * u + 'px ' + SANS; x.textBaseline = 'alphabetic'; x.lineJoin = x.lineCap = 'round'; const wd = s => x.measureText(s).width;
  const all = d.lines.flat(), marks = c.ticks(Math.min(...all), Math.max(...all)), named = d.names.length <= 4, n = d.lines[0].length;
  const nameW = named ? Math.min(76 * u, Math.max(...d.names.map(wd)) + 2 * u) : 0, top = 8 * u, bottom = h - 22 * u;
  const left = Math.max(...marks.map(m => wd(money(m)))) + 8 * u, right = w - nameW - 12 * u, lo = marks[0], hi = marks.at(-1);
  const X = i => n < 2 ? left : left + (right - left) * i / (n - 1), Y = v => bottom - (bottom - top) * (v - lo) / (hi - lo);
  const line = (x1, y1, x2, y2) => { x.beginPath(); x.moveTo(x1, y1); x.lineTo(x2, y2); x.stroke(); };
  x.lineWidth = u; for (const m of marks) { x.strokeStyle = m === 0 ? k.soft : k.grid; line(left, Y(m), right, Y(m)); x.fillStyle = k.soft; const s = money(m); x.fillText(s, left - 6 * u - wd(s), Y(m) + 4 * u); }
  const every = Math.max(1, Math.ceil((n - 1) * (Math.max(...d.labels.map(wd)) + 14 * u) / (right - left)));
  for (let i = 0; i < n; i += every) { const s = d.labels[i], half = wd(s) / 2; x.fillText(s, Math.max(0, Math.min(w - 2 * half, X(i) - half)), h - 5 * u); }
  if (pick !== null) { x.strokeStyle = k.soft; line(X(pick), top, X(pick), bottom); }
  x.lineWidth = 2 * u; d.lines.forEach((v, j) => { x.strokeStyle = slotColour(d.slots[j], k.dark); x.beginPath(); v.forEach((a, i) => i ? x.lineTo(X(i), Y(a)) : x.moveTo(X(i), Y(a))); x.stroke(); });
  d.lines.forEach((v, j) => { const i = pick ?? n - 1; for (const [r, f] of [[6, k.surface], [4, slotColour(d.slots[j], k.dark)]]) { x.fillStyle = f; x.beginPath(); x.arc(X(i), Y(v[i]), r * u, 0, 7); x.fill(); } });
  if (named) { // names at the line ends, nudged apart when lines finish close together
    const gap = 14 * u, order = d.names.map((_, i) => i).sort((a, b) => d.lines[b].at(-1) - d.lines[a].at(-1)), at = [];
    order.forEach((j, i) => at.push(Math.max(Y(d.lines[j].at(-1)), i ? at[i - 1] + gap : top))); for (let i = at.length - 1; i >= 0; i--) at[i] = Math.min(at[i], i === at.length - 1 ? bottom : at[i + 1] - gap);
    x.fillStyle = k.ink; order.forEach((j, i) => x.fillText(clip(x, d.names[j], nameW), right + 10 * u, at[i] + 4 * u));
  }
  return px => n < 2 ? 0 : Math.max(0, Math.min(n - 1, Math.round((px - left) / (right - left) * (n - 1))));
}

const W = 1080, M = 60, INK = '#12211c', SOFT = '#52645c', UP = '#0b6b50', DOWN = '#b9202c', RULE = '#d0dcd5';
/** Lays the result out down a page W units wide. With pageH it calls next() for a new page when something won't fit. */
function result(first, pageH, next, g, t, parts) {
  let x = first, y = 0; const r = g.rules, s = c.replay(g), net = c.payouts(r, s), pointed = r.set === 'RIICHI' || r.set === 'MCR', tone = n => n > 0 ? UP : n < 0 ? DOWN : SOFT;
  const text = (str, px, py, size, color, o = {}) => {
    const f = z => { x.font = (o.bold ? '600 ' : '') + z + 'px ' + (o.font || SANS); }; f(size); x.fillStyle = color; x.textBaseline = 'alphabetic';
    if (o.shrink) { const w = x.measureText(str).width; if (w > o.max) f(size * o.max / w); } else if (o.max) str = clip(x, str, o.max);
    x.fillText(str, o.right ? px - x.measureText(str).width : px, py);
  };
  const box = (a, b, w, h, q, color) => { x.fillStyle = color; x.beginPath(); if (q && x.roundRect) x.roundRect(a, b, w, h, q); else x.rect(a, b, w, h); x.fill(); };
  const rule = () => box(M, y, W - 2 * M, 2, 0, RULE), fits = h => !pageH || y + h <= pageH - M, turn = () => { x = next(); y = M; }, heading = str => { text(str, M, y + 40, 42, INK, { bold: 1 }); y += 72; };
  box(0, 0, W, 270, 0, '#0b4a3a'); box(M, 56, 116, 150, 20, '#1f8a66'); box(M, 56, 116, 138, 20, '#fbfbf4');
  text(t.ruleTile(r.set), M + 14, 157, 88, '#c5202e', { font: 'Tile' }); text(t.title(g), M + 150, 118, 56, '#fff', { bold: 1, max: W - 2 * M - 150 });
  text(t.under(g) + t(', ' + g.hands.length + ' hands', '，共' + g.hands.length + '鋪', '，共' + g.hands.length + '把'), M + 150, 178, 36, '#cfe6dc', { max: W - 2 * M - 150 }); y = 310;
  c.ranking(net).forEach((p, i) => {
    text(String(i + 1), M, y + 50, 44, SOFT); text(g.players[p], M + 64, y + 50, 48, INK, { bold: 1, max: 470 });
    if (pointed) text(t(c.points(s.scores[p]) + ' points', c.points(s.scores[p]) + '分', c.points(s.scores[p]) + '分'), M + 64, y + 90, 30, SOFT);
    text(c.money(net[p], r.currency, true), W - M, y + 50, 50, tone(net[p]), { bold: 1, right: 1 }); y += pointed ? 112 : 86;
  });
  y += 14; rule(); y += 34; heading(t('Who pays whom', '誰找數給誰', '谁付给谁')); const pays = c.settle(net);
  if (!pays.length) { text(t('Everyone is even', '打和', '打平'), M, y + 34, 40, INK); y += 64; }
  pays.forEach(p => { text(t(g.players[p.from] + ' pays ' + g.players[p.to], g.players[p.from] + ' 付給 ' + g.players[p.to], g.players[p.from] + ' 付给 ' + g.players[p.to]), M, y + 34, 40, INK, { max: 640 }); text(c.money(p.amount, r.currency), W - M, y + 34, 42, INK, { bold: 1, right: 1 }); y += 64; });
  if (parts.graph && g.hands.length) {
    const d = c.trackGame(g, String), space = pageH ? pageH - M - y - 230 : 560, h = space >= 300 ? Math.min(560, space) : 560;
    if (!fits(h + 230)) turn(); y += 20; rule(); y += 34; heading(t('Net win or loss after each hand', '每鋪後的輸贏', '每把后的输赢'));
    x.save(); x.translate(M, y); drawGraph(x, W - 2 * M, h, 2.5, d, { ink: INK, soft: SOFT, grid: RULE, surface: '#fff', dark: false }, v => t.native(r, v, false)); x.restore(); y += h + 16;
    d.names.forEach((n, i) => { const a = M + i * (W - 2 * M) / 4; box(a, y + 6, 22, 22, 11, slotColour(i, false)); text(n, a + 32, y + 28, 28, INK, { max: 196 }); }); y += 46;
    const note = t.graphNote(g); if (note) { text(note, M, y + 26, 28, SOFT); y += 40; }
  }
  if (parts.rounds && (g.hands.length || g.opening)) {
    const col = 130, said = W - 2 * M - 4 * col - 100, R = p => W - M - (3 - p) * col;
    const names = () => { g.players.forEach((n, p) => text(n, R(p), y + 28, 28, SOFT, { bold: 1, right: 1, max: col - 12 })); y += 42; rule(); y += 14; };
    const wrap = str => { x.font = '28px ' + SANS; const out = []; for (const para of str.split('\n')) { let l = ''; for (const w of para.match(/[\u2e80-\uffef]|[^\s\u2e80-\uffef]+\s*|\s+/g) || []) { if (l && x.measureText((l + w).trimEnd()).width > said) { out.push(l.trimEnd()); l = w; } else l += w; } out.push(l.trimEnd()); } return out.slice(0, 6).map(l => clip(x, l, said)); };
    const row = (label, what, v, signed = true, bold = false) => {
      const l = wrap(what), h = Math.max(l.length * 34, 38) + 22; if (!fits(h)) { turn(); names(); }
      text(label, M, y + 28, 26, SOFT, { max: 88, shrink: 1 }); l.forEach((z, i) => text(z, M + 96, y + 28 + i * 34, 28, INK));
      v.forEach((n, p) => text(t.native(r, n, signed), R(p), y + 28, 28, signed ? tone(n) : INK, { bold, right: 1, max: col - 12, shrink: 1 })); y += h;
    };
    if (!fits(320)) turn(); y += 20; rule(); y += 34; heading(t('Round breakdown', '各鋪詳情', '每把详情')); names(); const signed = r.set !== 'RIICHI', o = g.opening;
    if (o) row(t.short(Math.floor(o.turn / 4) % 4, o.turn % 4), t('Scores before using the app', '使用程式前的分數', '使用本应用前的分数'), o.scores, signed);
    g.hands.forEach((h, i) => { const q = s.steps[i]; row(t.short(q.wind, q.dealer), t.describe(g, h, q.values), q.deltas); });
    if (!fits(70)) turn(); rule(); y += 16; row('', signed ? t('Total', '合計', '合计') : t('Final points', '最終點數', '最终点数'), s.scores, signed, true);
  }
  return y + M - 20;
}
const canvas = (w, h, k) => { const a = document.createElement('canvas'); a.width = Math.floor(w); a.height = Math.floor(h); const x = a.getContext('2d'); x.fillStyle = '#fff'; x.fillRect(0, 0, a.width, a.height); x.scale(k, k); return x; };
const blob = (cv, type, q) => new Promise((ok, no) => cv.toBlob(b => b ? ok(b) : no(new Error('picture')), type, q));
export const fontReady = () => document.fonts.load('88px Tile', '番').catch(() => {});
export async function resultPicture(g, t, parts) {
  await fontReady(); const h = result(canvas(1, 1, 1), null, null, g, t, parts), k = Math.min(1, 12000 / h), x = canvas(W * k, h * k, k); result(x, null, null, g, t, parts); return blob(x.canvas, 'image/png');
}
export async function resultPages(g, t, parts) { await fontReady(); const k = 1240 / W, H = 1754, out = [], next = () => { const x = canvas(1240, H, k); out.push(x.canvas); return x; }; result(next(), H / k, next, g, t, parts); return out; }
/** A4 pages, each holding one JPEG. */
export async function resultPdf(g, t, parts) {
  const pages = await resultPages(g, t, parts), enc = new TextEncoder(), body = [], at = []; let size = 0;
  const put = v => { const b = typeof v === 'string' ? enc.encode(v) : v; body.push(b); size += b.length; }, obj = (n, f) => { at[n] = size; put(n + ' 0 obj\n'); f(); put('\nendobj\n'); }, stream = (dict, b) => { put(`<<${dict}/Length ${b.length}>>stream\n`); put(b); put('\nendstream'); };
  put('%PDF-1.4\n%\u00e2\u00e3\n'); obj(1, () => put('<</Type/Catalog/Pages 2 0 R>>')); obj(2, () => put(`<</Type/Pages/Count ${pages.length}/Kids[${pages.map((_, i) => 3 + i * 3 + ' 0 R').join(' ')}]>>`));
  for (let i = 0; i < pages.length; i++) {
    const n = 3 + i * 3, p = pages[i], jpg = new Uint8Array(await (await blob(p, 'image/jpeg', .93)).arrayBuffer());
    obj(n, () => put(`<</Type/Page/Parent 2 0 R/MediaBox[0 0 595 842]/Resources<</XObject<</P ${n + 2} 0 R>>>>/Contents ${n + 1} 0 R>>`)); obj(n + 1, () => stream('', enc.encode('595 0 0 842 0 0 cm /P Do')));
    obj(n + 2, () => stream(`/Type/XObject/Subtype/Image/Width ${p.width}/Height ${p.height}/ColorSpace/DeviceRGB/BitsPerComponent 8/Filter/DCTDecode`, jpg));
  }
  const start = size; put(`xref\n0 ${at.length}\n0000000000 65535 f \n` + at.slice(1).map(a => String(a).padStart(10, '0') + ' 00000 n \n').join('') + `trailer<</Size ${at.length}/Root 1 0 R>>\nstartxref\n${start}\n%%EOF`);
  return new Blob(body, { type: 'application/pdf' });
}
