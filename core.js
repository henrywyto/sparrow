// Scoring rules, settlement and running totals. A port of the Android app's core/ folder: change both together.
// web/test/parity.mjs checks this file against results worked out by the Android app.
import { PATTERNS } from './patterns.js';

export const SETS = ['HK', 'TW', 'RIICHI', 'MCR'];
const P4 = [0, 1, 2, 3];
const sum = a => a.reduce((x, y) => x + y, 0);

/* ---------- money ---------- */
// To add a currency: a line here, and its name in app.js. Amounts are in hundredths, even for currencies that only use whole units.
// stakes and stake: Hong Kong rules. per1000: Riichi, worth of 1,000 points. perPoint: Chinese Official.
export const CURRENCIES = [
  { code: 'HKD', symbol: 'HK$', stakes: [25, 50, 100], stake: 50, roundings: [10, 50, 100], roundTo: 10, twBase: 3000, twTai: 1000, per1000: 500, perPoint: 100 },
  { code: 'CNY', symbol: 'CN¥', stakes: [25, 50, 100], stake: 50, roundings: [10, 50, 100], roundTo: 10, twBase: 3000, twTai: 1000, per1000: 500, perPoint: 100 },
  { code: 'TWD', symbol: 'NT$', stakes: [100, 200, 500], stake: 200, roundings: [100, 500, 1000], roundTo: 100, twBase: 10000, twTai: 2000, per1000: 2000, perPoint: 500 },
  { code: 'JPY', symbol: 'JP¥', stakes: [500, 1000, 2000], stake: 1000, roundings: [100, 1000, 5000, 10000], roundTo: 1000, twBase: 60000, twTai: 20000, per1000: 10000, perPoint: 2000 },
  { code: 'GBP', symbol: '£', stakes: [5, 10, 25], stake: 5, roundings: [1, 10, 50, 100], roundTo: 1, twBase: 300, twTai: 100, per1000: 50, perPoint: 10 },
];
const currency = code => CURRENCIES.find(c => c.code === code) || CURRENCIES[0];
export const symbol = code => currency(code).symbol;
const group = n => String(n).replace(/\B(?=(\d{3})+$)/g, ',');
export function money(cents, code = 'HKD', sign = false, short = false) {
  const abs = Math.abs(cents), s = symbol(code);
  return (cents < 0 ? '\u2212' : sign && cents > 0 ? '+' : '') + (short ? s.slice(-1) : s) + group(Math.floor(abs / 100)) + (abs % 100 ? '.' + String(abs % 100).padStart(2, '0') : '');
}
export const points = (n, sign = false) => (n < 0 ? '\u2212' : sign && n > 0 ? '+' : '') + group(Math.abs(n));

/* ---------- rules ---------- */
export function hkTable(chicken, half) {
  let v = chicken * 4; const out = [];
  for (let f = 0; f <= 13; f++) { out.push(v); v = f < 4 || !half ? v * 2 : f % 2 === 0 ? v * 3 / 2 : v * 4 / 3; if (!Number.isInteger(v)) v = Math.floor(v); }
  return out;
}
export const hkStakes = code => currency(code).stakes;
export const roundings = code => currency(code).roundings;
const base = () => ({
  set: 'HK', currency: 'HKD', minFaan: 3, limitFaan: 10, table: hkTable(50, true), splitThree: true, roundTo: 10,
  twBase: 3000, twTai: 1000, dealerTai: true, stayOnDraw: true, start: 25000, ret: 30000, umaHigh: 20, umaLow: 10, rate: 500,
});
const plain = set => set === 'MCR' ? { ...base(), set, rate: 100, stayOnDraw: false } : { ...base(), set };
export function withStakesFor(r, code) {
  const x = currency(code);
  return { ...r, currency: code, table: hkTable(x.stake, true), roundTo: x.roundTo, twBase: x.twBase, twTai: x.twTai, rate: r.set === 'MCR' ? x.perPoint : x.per1000 };
}
export const defaultRules = (set, code = 'HKD') => withStakesFor(plain(set), code);
export const relabelled = (r, code) => ({ ...r, currency: code, roundTo: roundings(code).includes(r.roundTo) ? r.roundTo : roundings(code)[0] });
export const sameRules = (a, b) => Object.keys(base()).every(k => JSON.stringify(a[k]) === JSON.stringify(b[k]));

export const freshOpening = r => ({ scores: P4.map(() => r.set === 'RIICHI' ? r.start : 0), turn: 0, streak: 0, pot: 0 });
export const openingOff = (o, r) => sum(o.scores) + o.pot - (r.set === 'RIICHI' ? 4 * r.start : 0);
export const sameOpening = (a, b) => a.turn === b.turn && a.streak === b.streak && a.pot === b.pot && a.scores.every((x, i) => x === b.scores[i]);

/* ---------- hand patterns ---------- */
export const patternsFor = set => PATTERNS[set];
const byId = Object.fromEntries(SETS.map(s => [s, new Map(PATTERNS[s].map(p => [p.zh, p]))]));
export const pattern = (set, id) => byId[set].get(id);
const openValue = p => p.open === undefined ? p.value : p.open;
export const patternValue = (p, open) => open ? openValue(p) : p.value;
export const usable = (p, selfDraw, open) => (!p.when || (p.when === 'SELF_DRAW') === selfDraw) && !(open && openValue(p) === 0);
export const blocked = (set, picks, id) => Object.keys(picks).some(k => k !== id && (pattern(set, k)?.ex || []).includes(id));
export function toggle(set, picks, p) {
  const n = picks[p.zh] || 0; let out = { ...picks };
  if (n >= (p.max || 1)) { delete out[p.zh]; if (set === 'RIICHI' && (p.zh === '立直' || p.zh === '雙立直')) delete out['一發']; return out; }
  for (const x of p.ex || []) delete out[x];
  out[p.zh] = n + 1;
  if (set === 'RIICHI' && p.zh === '一發' && !out['立直'] && !out['雙立直']) out['立直'] = 1;
  return out;
}

/* ---------- scoring ---------- */
export const newWin = (player, more) => ({ player, byPattern: true, total: 0, fu: 30, yakuman: 0, picks: {}, extra: 0, open: false, ...more });
export const newHand = (type, more) => ({ type, wins: [], discarder: null, liable: null, riichi: [], tenpai: [], abortive: false, offender: 0, penaltyEach: 0, time: 0, rules: null, ...more });
const val = (n, fu = 0, yakuman = 0, problem = null) => ({ n, fu, yakuman, problem });

export function evaluate(r, w, selfDraw) {
  const riichi = r.set === 'RIICHI';
  const picks = Object.entries(w.picks).map(([id, c]) => [pattern(r.set, id), c]).filter(([p]) => p && usable(p, selfDraw, w.open && riichi));
  const total = sum(picks.map(([p, c]) => p.value * c)), self = selfDraw ? 1 : 0;
  if (r.set === 'HK') { const n = (w.byPattern ? total + w.extra : w.total) + self; return val(Math.min(n, r.limitFaan), 0, 0, n < r.minFaan ? 'BELOW_MINIMUM' : null); }
  if (r.set === 'TW') return val((w.byPattern ? total + w.extra : w.total) + self);
  if (r.set === 'MCR') {
    if (!w.byPattern) return val(w.total, 0, 0, w.total < 8 ? 'BELOW_MINIMUM' : null);
    const n = total + (selfDraw && !['不求人', '妙手回春', '槓上開花'].some(k => k in w.picks) ? 1 : 0);
    return val(n + w.extra, 0, 0, n < 8 ? 'BELOW_MINIMUM' : null);
  }
  if (!w.byPattern) return w.yakuman > 0 ? val(13 * w.yakuman, 0, w.yakuman) : val(w.total, w.fu, 0, w.total < 1 ? 'EMPTY' : null);
  const yakuman = picks.filter(([p]) => p.yakuman).length; if (yakuman) return val(13 * yakuman, 0, yakuman);
  let yaku = sum(picks.map(([p, c]) => patternValue(p, w.open) * c)); if (selfDraw && !w.open) yaku++;
  const fu = '七對子' in w.picks && !w.open ? 25 : '平和' in w.picks && !w.open ? (selfDraw ? 20 : 30) : w.fu;
  return val(yaku + w.extra, fu, 0, yaku === 0 ? 'NO_YAKU' : null);
}
export function riichiBase(v) {
  if (v.yakuman > 0) return 8000 * v.yakuman;
  return v.n >= 13 ? 8000 : v.n >= 11 ? 6000 : v.n >= 8 ? 4000 : v.n >= 6 ? 3000 : v.n >= 5 ? 2000 : Math.min(2000, v.fu * 2 ** (2 + v.n));
}
const up100 = n => Math.ceil(n / 100) * 100;
export function hkSelfDrawShare(r, faan) {
  const a = r.table[faan], q = r.roundTo;
  return r.splitThree ? Math.floor((2 * a + 3 * q) / (6 * q)) * q : Math.floor((a + q) / (2 * q)) * q;
}

/** Everything is worked out again from the list of hands, so any past hand can be edited or removed. */
export function replay(game) {
  const open = game.opening || freshOpening(game.rules), scores = [...open.scores]; let { turn, streak, pot } = open;
  const steps = game.hands.map(h => {
    const r = h.rules || game.rules, dealer = turn % 4, d = [0, 0, 0, 0], pay = (from, to, n) => { d[from] -= n; d[to] += n; };
    const selfDraw = h.discarder === null, values = h.wins.map(w => evaluate(r, w, selfDraw)), step = { wind: Math.floor(turn / 4) % 4, dealer, streak, deltas: d, values };
    const sticks = () => { if (r.set === 'RIICHI') h.riichi.forEach(p => { d[p] -= 1000; pot += 1000; }); };
    if (h.type === 'PENALTY') P4.forEach(p => { if (p !== h.offender) pay(h.offender, p, h.penaltyEach); });
    else if (h.type === 'DRAW') {
      sticks(); const t = h.tenpai;
      if (r.set === 'RIICHI' && !h.abortive && t.length > 0 && t.length < 4) P4.forEach(p => { d[p] += t.includes(p) ? 3000 / t.length : -3000 / (4 - t.length); });
      const stays = r.set === 'RIICHI' ? h.abortive || t.includes(dealer) : r.set === 'MCR' ? false : r.stayOnDraw;
      streak = r.set === 'RIICHI' || stays ? streak + 1 : 0; if (!stays) turn++;
    } else {
      const payer = (p, winner) => selfDraw && h.liable !== null && h.liable !== winner ? h.liable : p;
      sticks();
      let first = null; const near = w => (w.player - (h.discarder === null ? w.player : h.discarder) + 4) % 4;
      h.wins.forEach(w => { if (first === null || near(w) < near(first)) first = w; });
      h.wins.forEach((w, i) => {
        const v = values[i], me = w.player, losers = P4.filter(p => p !== me);
        if (r.set === 'HK') { if (selfDraw) losers.forEach(p => pay(payer(p, me), me, hkSelfDrawShare(r, v.n))); else pay(h.discarder, me, r.table[v.n]); }
        else if (r.set === 'TW') {
          const owed = p => r.twBase + r.twTai * (v.n + (r.dealerTai && (p === dealer || me === dealer) ? 1 + 2 * streak : 0));
          if (selfDraw) losers.forEach(p => pay(payer(p, me), me, owed(p))); else pay(h.discarder, me, owed(h.discarder));
        } else if (r.set === 'MCR') losers.forEach(p => pay(p, me, selfDraw || p === h.discarder ? 8 + v.n : 8));
        else {
          const b = riichiBase(v), honba = w === first ? streak : 0;
          if (selfDraw) losers.forEach(p => pay(p, me, up100(me === dealer || p === dealer ? b * 2 : b) + 100 * honba));
          else pay(h.discarder, me, up100(b * (me === dealer ? 6 : 4)) + 300 * honba);
        }
      });
      if (first) { d[first.player] += pot; pot = 0; }
      if (r.set !== 'MCR' && h.wins.some(w => w.player === dealer)) streak++; else { streak = 0; turn++; }
    }
    P4.forEach(p => { scores[p] += d[p]; });
    return step;
  });
  return { steps, scores, turn, streak, pot, dealer: turn % 4, wind: Math.floor(turn / 4) % 4 };
}

export const ranking = scores => [...P4].sort((a, b) => scores[b] - scores[a] || a - b);
/** Each player's result in cents. Always adds up to zero. */
export function payouts(r, s) {
  if (r.set === 'HK' || r.set === 'TW') return [...s.scores];
  if (r.set === 'MCR') return s.scores.map(x => x * r.rate);
  if (s.scores.every(x => x === r.start)) return [0, 0, 0, 0];
  const order = ranking(s.scores), uma = [r.umaHigh, r.umaLow, -r.umaLow, -r.umaHigh], out = [0, 0, 0, 0];
  for (let i = 1; i < 4; i++) out[order[i]] = Math.trunc((s.scores[order[i]] - r.ret) * r.rate / 1000) + uma[i] * r.rate;
  out[order[0]] = -sum(out); return out;
}
/** Fewest transfers for four players: exact matches first, then largest against largest. */
export function settle(net) {
  const left = [...net], out = [];
  const move = (from, to) => { const amount = Math.min(-left[from], left[to]); left[from] += amount; left[to] -= amount; out.push({ from, to, amount }); };
  for (const a of P4) for (const b of P4) if (left[a] < 0 && left[a] === -left[b]) move(a, b);
  while (left.some(x => x)) {
    const from = left.indexOf(Math.min(...left)), to = left.indexOf(Math.max(...left));
    if (left[from] >= 0 || left[to] <= 0) break; move(from, to);
  }
  return out.sort((a, b) => b.amount - a.amount);
}

/* ---------- across games ---------- */
const two = n => String(n).padStart(2, '0');
export const localDay = t => { const d = new Date(t); return d.getFullYear() + '-' + two(d.getMonth() + 1) + '-' + two(d.getDate()); };
export const sortDay = g => g.day || localDay(g.id);
const counted = g => g.hands.length > 0 || !!g.opening;

export function stats(games) {
  const out = new Map();
  for (const g of games.filter(counted)) {
    const s = replay(g), net = payouts(g.rules, s), cur = g.rules.currency;
    g.players.forEach((name, p) => {
      const o = out.get(name) || { name, games: 0, net: {}, hands: 0, wins: 0, selfDraws: 0, dealIns: 0, best: {} }; out.set(name, o);
      const won = g.hands.filter(h => h.wins.some(w => w.player === p));
      o.games++; o.net[cur] = (o.net[cur] || 0) + net[p]; o.hands += g.hands.filter(h => h.type !== 'PENALTY').length;
      o.wins += won.length; o.selfDraws += won.filter(h => h.discarder === null).length;
      o.dealIns += g.hands.filter(h => h.type === 'WIN' && h.discarder === p).length;
      g.hands.forEach((h, i) => h.wins.forEach((w, j) => { if (w.player === p) o.best[g.rules.set] = Math.max(o.best[g.rules.set] || 0, s.steps[i].values[j].n); }));
    });
  }
  const main = games[0]?.rules.currency, key = o => main in o.net ? o.net[main] : -Infinity;
  return [...out.values()].map((o, i) => [o, i]).sort(([a, i], [b, j]) => (key(a) === key(b) ? i - j : key(b) - key(a))).map(x => x[0]);
}

export function trackGame(g, label) {
  const from = g.rules.set === 'RIICHI' ? g.rules.start : 0, steps = replay(g).steps, first = (g.opening || freshOpening(g.rules)).scores;
  const lines = P4.map(p => { let v = first[p] - from; return [v, ...steps.map(s => (v += s.deltas[p]))]; });
  return { names: g.players, slots: P4, lines, labels: lines[0].map((_, i) => label(i)) };
}
export const MAX_LINES = 6;
export function trackGames(all, shown, currency, label) {
  const played = g => g.rules.currency === currency && counted(g), count = new Map();
  all.filter(played).forEach(g => g.players.forEach(n => count.set(n, (count.get(n) || 0) + 1)));
  const top = [...count].sort((a, b) => b[1] - a[1] || (a[0] < b[0] ? -1 : 1)).slice(0, MAX_LINES).map(x => x[0]);
  const games = shown.filter(played).sort((a, b) => (sortDay(a) < sortDay(b) ? -1 : sortDay(a) > sortDay(b) ? 1 : a.id - b.id));
  if (games.length < 2) return null;
  const nets = games.map(g => { const n = payouts(g.rules, replay(g)); return new Map(g.players.map((x, i) => [x, n[i]])); });
  const here = top.map((_, i) => i).filter(i => nets.some(n => n.has(top[i]))); if (!here.length) return null;
  return { names: here.map(i => top[i]), slots: here, lines: here.map(i => { let v = 0; return [0, ...nets.map(n => (v += n.get(top[i]) || 0))]; }), labels: [label(null), ...games.map(label)] };
}
export function ticks(lo, hi) {
  const a = Math.min(lo, 0), b = Math.max(hi, 0); if (a === b) return [-100, 0, 100];
  const rough = Math.max((b - a) / 4, 1), ten = 10 ** Math.floor(Math.log10(rough));
  const step = Math.max(1, Math.trunc([1, 2, 2.5, 5, 10].find(x => x * ten >= rough - 1e-9) * ten)), out = [];
  for (let i = Math.floor(a / step); i <= Math.floor((b + step - 1) / step); i++) out.push(i * step + 0);
  return out;
}

/** A language tag as EN, HANT or HANS. Hong Kong, Macau and Taiwan read Traditional Chinese unless the script says otherwise. */
export const langOf = tag => !/^zh\b/i.test(tag) ? 'EN' : /-hant\b/i.test(tag) || !/-hans\b/i.test(tag) && /-(hk|mo|tw)\b/i.test(tag) ? 'HANT' : 'HANS';

/* ---------- saved data and backups (the same file as the Android app) ---------- */
export const emptyData = () => ({ games: [], look: null, chinese: null, simplified: false, currency: 'HKD', lastRules: {} });
const bad = () => { throw new Error('not a backup'); };
const int = (v, d) => v === undefined ? d ?? bad() : Number.isSafeInteger(v) ? v : bad();
const flag = (v, d) => v === undefined ? d : typeof v === 'boolean' ? v : bad();
const str = (v, max = 200) => typeof v === 'string' ? v.slice(0, max) : bad();
const seat = v => Number.isInteger(v) && v >= 0 && v < 4 ? v : bad();
const seatOr = v => v === undefined || v === null ? null : seat(v);
const list = v => v === undefined ? [] : Array.isArray(v) ? v : bad();
const four = v => Array.isArray(v) && v.length === 4 ? v : bad();
const oneOf = (v, all) => all.includes(v) ? v : bad();
function cleanRules(r) {
  if (!r || typeof r !== 'object') bad(); const d = plain(oneOf(r.set ?? 'HK', SETS)), out = {};
  for (const k of Object.keys(base())) out[k] = k === 'set' ? d.set : k === 'currency' ? (CURRENCIES.some(c => c.code === r[k]) ? r[k] : 'HKD') : k === 'table' ? (r.table === undefined ? d.table : list(r.table).map(x => int(x))) : typeof d[k] === 'boolean' ? flag(r[k], d[k]) : int(r[k], d[k]);
  if (out.table.length !== 14 || out.limitFaan < 0 || out.limitFaan > 13 || out.roundTo < 1) bad(); return out;
}
function cleanGame(g) {
  const rules = cleanRules(g.rules), out = {
    id: int(g.id), rules, players: four(g.players).map(n => str(n, 40)), ended: flag(g.ended, false),
    hands: list(g.hands).map(h => ({
      type: oneOf(h.type, ['WIN', 'DRAW', 'PENALTY']), discarder: seatOr(h.discarder), liable: seatOr(h.liable), riichi: list(h.riichi).map(seat), tenpai: list(h.tenpai).map(seat),
      abortive: flag(h.abortive, false), offender: seat(h.offender ?? 0), penaltyEach: int(h.penaltyEach, 0), time: int(h.time, 0), rules: h.rules ? cleanRules(h.rules) : null,
      wins: list(h.wins).map(w => ({ player: seat(w.player), byPattern: flag(w.byPattern, true), total: int(w.total, 0), fu: int(w.fu, 30), yakuman: int(w.yakuman, 0), extra: int(w.extra, 0), open: flag(w.open, false),
        picks: Object.fromEntries(Object.entries(w.picks || {}).filter(([k]) => pattern(rules.set, k)).map(([k, v]) => [k, int(v)])) })),
    })),
    opening: g.opening ? { scores: four(g.opening.scores).map(x => int(x)), turn: int(g.opening.turn, 0), streak: int(g.opening.streak, 0), pot: int(g.opening.pot, 0) } : null,
    name: g.name === undefined ? '' : str(g.name), day: g.day ? (/^\d{4}-\d\d-\d\d$/.test(g.day) && !isNaN(Date.parse(g.day)) ? g.day : bad()) : null,
  };
  if (!replay(out).scores.every(Number.isSafeInteger)) bad(); return out;
}
/** Checks every value, so a damaged or tampered file is refused as a whole. */
export function readBackup(text) {
  const d = JSON.parse(text); if (!d || typeof d !== 'object' || Array.isArray(d) || !Array.isArray(d.games)) bad();
  const out = { ...emptyData(), games: d.games.map(cleanGame) };
  if (['LIGHT', 'DARK', 'GLASS'].includes(d.look)) out.look = d.look; if (typeof d.chinese === 'boolean') out.chinese = d.chinese; if (typeof d.simplified === 'boolean') out.simplified = d.simplified;
  if (CURRENCIES.some(c => c.code === d.currency)) out.currency = d.currency;
  for (const s of SETS) if (d.lastRules?.[s]) out.lastRules[s] = cleanRules(d.lastRules[s]);
  return out;
}
export function merge(mine, other) {
  const all = new Map(mine.games.map(g => [g.id, g]));
  other.games.forEach(g => { const a = all.get(g.id); if (!a || g.hands.length > a.hands.length) all.set(g.id, g); });
  return { ...mine, games: [...all.values()].sort((a, b) => b.id - a.id), lastRules: { ...other.lastRules, ...mine.lastRules } };
}
