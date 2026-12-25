// Screens and behaviour. Every change redraws the page as text, and morph() applies only the differences, so typing and focus aren't disturbed.
import * as c from './core.js';
import { setGlass, refresh } from './glass.js';
import * as D from './draw.js';

const KEY = 'sparrow', app = document.getElementById('app'), dlg = document.getElementById('dlg'), toastBox = document.getElementById('toast');
const WINDS = ['東', '南', '西', '北'], WINDS_CN = ['东', '南', '西', '北'], WINDS_EN = ['East', 'South', 'West', 'North'], P4 = [0, 1, 2, 3];
const esc = s => String(s).replace(/[&<>"']/g, m => '&#' + m.charCodeAt(0) + ';');
const isIOS = /iPhone|iPad|iPod/.test(navigator.userAgent) || (navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1);
const standalone = () => matchMedia('(display-mode: standalone)').matches || navigator.standalone === true;

/* ---------- saved data ---------- */
let data = load(), stack = [{ t: 'home' }], tab = 0, filter = null, showGraph = false, modal = null, picks = {}, install = null;
const parts = { rounds: true, graph: true }; let pdf = true;
function load() {
  const raw = localStorage.getItem(KEY); if (!raw) return c.emptyData();
  try { return c.readBackup(raw); } catch (e) { localStorage.setItem(KEY + '-unreadable-' + Date.now(), raw); return c.emptyData(); } // kept, not overwritten
}
function save(next) {
  data = next;
  try { localStorage.setItem(KEY, JSON.stringify(data)); } catch (e) { toast(t('This browser couldn\u2019t save your scores. Save a backup in Settings now.', '瀏覽器未能儲存紀錄，請立即在設定儲存備份。', '浏览器无法保存记录，请立即在设置中保存备份。'), 9000); }
  if (data.games.length === 1 && navigator.storage?.persist) navigator.storage.persist().catch(() => {});
}
addEventListener('storage', e => { if (e.key === KEY) { data = load(); render(); } }); // changed in another tab
const game = id => data.games.find(g => g.id === id);
const update = (id, f) => save({ ...data, games: data.games.map(g => g.id === id ? f(g) : g) });

/* ---------- words ---------- */
const lang = () => data.chinese === null ? c.langOf(navigator.language) : !data.chinese ? 'EN' : data.simplified ? 'HANS' : 'HANT';
const zh = () => lang() !== 'EN', TAGS = { EN: 'en-GB', HANT: 'zh-Hant-HK', HANS: 'zh-Hans-CN' };
const t = (en, z, cn) => ({ EN: en, HANT: z, HANS: cn })[lang()];
const NAMES = { HK: ['Hong Kong', '香港麻雀', '香港麻将'], TW: ['Taiwanese', '台灣麻雀', '台湾麻将'], RIICHI: ['Japanese Riichi', '日本立直麻雀', '日本立直麻将'], MCR: ['Chinese Official', '國標麻雀', '国标麻将'] };
const NOTES = { HK: ['13 tiles, scored in faan', '13張，計番', '13张，计番'], TW: ['16 tiles, scored in tai', '16張，計台', '16张，计台'], RIICHI: ['13 tiles, han and fu', '13張，計翻符', '13张，计番符'], MCR: ['13 tiles, 8-point minimum', '13張，8分起和', '13张，8分起和'] };
const cash = r => r.set === 'HK' || r.set === 'TW';
const when = (iso, o) => new Intl.DateTimeFormat(TAGS[lang()], o).format(new Date(iso + 'T12:00'));
Object.assign(t, {
  rules: s => t(...NAMES[s]), ruleTile: s => ({ HK: '番', TW: '台', RIICHI: '立', MCR: '國' })[s],
  amount: (s, n) => ({ HK: t(n + ' faan', n + '番', n + '番'), TW: t(n + ' tai', n + '台', n + '台'), RIICHI: t(n + ' han', n + '翻', n + '番'), MCR: t(n === 1 ? '1 point' : n + ' points', n + '分', n + '分') })[s],
  value: (r, v) => r.set !== 'RIICHI' ? t.amount(r.set, v.n) : v.yakuman > 1 ? t(v.yakuman + '× yakuman', v.yakuman + '倍役滿', v.yakuman + '倍役满') : v.yakuman === 1 || v.n >= 13 ? t('Yakuman', '役滿', '役满') : v.n >= 5 ? t.amount(r.set, v.n) : t(`${v.n} han ${v.fu} fu`, `${v.n}翻${v.fu}符`, `${v.n}番${v.fu}符`),
  round: (s, w, d) => s === 'RIICHI' ? t(`${WINDS_EN[w]} ${d + 1}`, `${WINDS[w]}${d + 1}局`, `${WINDS_CN[w]}${d + 1}局`) : t(`${WINDS_EN[w]} round, hand ${d + 1}`, `${WINDS[w]}圈 第${d + 1}局`, `${WINDS_CN[w]}圈 第${d + 1}局`),
  short: (w, d) => t(`${WINDS_EN[w]} ${d + 1}`, `${WINDS[w]}${d + 1}`, `${WINDS_CN[w]}${d + 1}`),
  streak: (s, n) => !n ? '' : s === 'RIICHI' ? t('Honba ' + n, n + '本場', n + '本场') : t('Dealer stays ×' + n, '連莊 ' + n, '连庄 ' + n),
  describe: (g, h, v) => h.type === 'DRAW' ? (h.abortive ? t('Abortive draw', '途中流局', '途中流局') : t('Draw', '流局', '流局')) : h.type === 'PENALTY' ? t(g.players[h.offender] + ' paid a penalty', g.players[h.offender] + ' 罰款', g.players[h.offender] + ' 罚款')
    : h.wins.map((w, i) => { const a = g.players[w.player]; return (h.discarder === null ? t(a + ' self-drew', a + ' 自摸', a + ' 自摸') : t(`${a} won off ${g.players[h.discarder]}`, `${a} 食 ${g.players[h.discarder]}`, `${a} 胡牌（${g.players[h.discarder]} 点炮）`)) + t(', ', '，', '，') + t.value(g.rules, v[i]); }).join('\n'),
  native: (r, n, sign = true) => cash(r) ? c.money(n, r.currency, sign, true) : c.points(n, sign),
  title: g => g.name || t.rules(g.rules.set), day: iso => when(iso, { day: 'numeric', month: zh() ? 'long' : 'short', year: 'numeric' }), dayShort: g => when(c.sortDay(g), { day: 'numeric', month: zh() ? 'long' : 'short' }),
  date: g => t.day(c.sortDay(g)) + (g.day ? '' : t(', ', ' ', ' ') + new Intl.DateTimeFormat('en-GB', { hour: '2-digit', minute: '2-digit' }).format(g.id)),
  under: g => g.name ? t.rules(g.rules.set) + t(', ', '，', '，') + t.date(g) : t.date(g),
  graphNote: g => g.rules.set === 'RIICHI' ? t('Points won or lost, before the placement bonus.', '以點數計算，未計順位馬。', '按点数计算，未计顺位马。') : null,
  currency: code => ({ HKD: t('Hong Kong dollar (HK$)', '港幣（HK$）', '港币（HK$）'), CNY: t('Chinese yuan (CN¥)', '人民幣（CN¥）', '人民币（CN¥）'), TWD: t('New Taiwan dollar (NT$)', '新台幣（NT$）', '新台币（NT$）'), JPY: t('Japanese yen (JP¥)', '日圓（JP¥）', '日元（JP¥）'), GBP: t('British pound (£)', '英鎊（£）', '英镑（£）') })[code],
});

/* ---------- pieces ---------- */
const look = () => data.look || (matchMedia('(prefers-color-scheme: dark)').matches ? 'DARK' : 'LIGHT');
const glass = () => look() === 'GLASS';
const gl = () => glass() ? '<canvas class="gl" aria-hidden="true"></canvas>' : '';
const act = (a, v) => ` data-a="${a}"` + (v === undefined ? '' : ` data-v="${esc(typeof v === 'string' ? v : JSON.stringify(v))}"`);
const card = (title, body, lite) => `<section class="${lite ? 'lite' : 'card'}">${lite ? '' : gl()}${title ? `<h2>${esc(title)}</h2>` : ''}${body}</section>`;
const note = (s, cls = '') => s ? `<p class="note ${cls}">${esc(s)}</p>` : '';
const h2 = s => `<h2>${esc(s)}</h2>`;
const big = (s, a, on = true, v) => `<button class="big"${act(a, v)}${on ? '' : ' disabled'}>${esc(s)}</button>`;
const quiet = (s, a, o = {}) => `<button class="quiet ${o.cls || ''}"${act(a, o.v)}${o.off ? ' disabled' : ''}>${esc(s)}</button>`;
const flow = (s, role = '', label = '') => `<div class="flow"${role ? ` role="${role}"` : ''}${label ? ` aria-label="${esc(label)}"` : ''}>${s}</div>`;
const chip = (s, on, a, v, o = {}) => `<button class="chip" ${o.radio ? `role="radio" aria-checked="${on}"` : `aria-pressed="${on}"`}${act(a, v)}${o.off ? ' disabled' : ''}>${esc(s)}${o.tail ? ` <small>${esc(o.tail)}</small>` : ''}</button>`;
const pick = (opts, value, a, label) => flow(opts.map(([v, s]) => chip(s, v === value, a, v, { radio: true })).join(''), 'radiogroup', label);
const step = (label, value, lo, hi, a, show = String, by = 1) => `<div class="r step"><span class="g">${esc(label)}</span><button class="round" aria-label="${esc(t('Less: ', '減少：', '减少：') + label)}"${act(a, value - by)}${value - by < lo ? ' disabled' : ''}>\u2212</button><output>${esc(show(value))}</output><button class="round" aria-label="${esc(t('More: ', '增加：', '增加：') + label)}"${act(a, value + by)}${value + by > hi ? ' disabled' : ''}>+</button></div>`;
const toggle = (label, on, a) => `<button class="sw" role="switch" aria-checked="${on}"${act(a, !on)}><span>${esc(label)}</span><i></i></button>`;
const tick = (label, on, a) => `<button class="tick" role="checkbox" aria-checked="${on}"${act(a, !on)}><i></i><span>${esc(label)}</span></button>`;
const field = (label, value, a, o = {}) => `<label class="fld"><span>${esc(label)}</span><div class="box">${o.prefix ? `<span>${esc(o.prefix)}</span>` : ''}<input id="${o.id || a + (o.v ?? '')}" data-i="${a}"${o.v !== undefined ? ` data-v="${o.v}"` : ''} type="${o.type || 'text'}" value="${esc(value)}"${o.num ? ` inputmode="${o.num}" data-num="${o.num}"` : ''}${o.max ? ` maxlength="${o.max}"` : ''} placeholder="${esc(o.hint || '')}" autocomplete="off" enterkeyhint="done"></div></label>`;
const showNum = (v, cents) => !cents ? String(v) : v % 100 ? (v / 100).toFixed(2) : String(v / 100);
const readNum = (s, cents) => { const m = /^(\d*)(?:\.(\d{0,2}))?$/.exec(s.trim()); return m ? cents ? +(m[1] || 0) * 100 + +((m[2] || '').padEnd(2, '0')) : +(m[1] || 0) : null; };
const numField = (label, value, a, cur, o = {}) => field(label, showNum(value, !!cur), a, { ...o, prefix: cur ? c.symbol(cur) : '', num: cur ? 'decimal' : 'numeric', max: 9 });
const tile = (ch, w, cls = '') => `<span class="tile ${cls}" style="--w:${w}px" aria-hidden="true">${ch}</span>`;
const tone = n => n > 0 ? 'up' : n < 0 ? 'dn' : 'zz';
const amt = (s, n) => `<b class="amt ${n === null ? '' : tone(n)}">${esc(s)}</b>`;
const deltas = (g, d, signed = true) => `<div class="deltas">${P4.map(i => `<div><span>${esc(g.players[i])}</span>${amt(t.native(g.rules, d[i], signed), signed ? d[i] : null)}</div>`).join('')}</div>`;
const ICON = { back: 'M15 5l-7 7 7 7M8.5 12H21', list: 'M8 6h12M8 12h12M8 18h12M3.5 6h.01M3.5 12h.01M3.5 18h.01', user: 'M12 12a4 4 0 100-8 4 4 0 000 8zM4 20c0-3.5 3.5-5.5 8-5.5s8 2 8 5.5', gear: 'M12 15.2a3.2 3.2 0 100-6.4 3.2 3.2 0 000 6.4zM12 2.8v3M12 18.2v3M2.8 12h3M18.2 12h3M5.5 5.5l2.1 2.1M16.4 16.4l2.1 2.1M5.5 18.5l2.1-2.1M16.4 7.6l2.1-2.1' };
const icon = k => `<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.1" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="${ICON[k]}"/></svg>`;
const page = (title, body, bar, o = {}) => ({ wide: o.wide, html: `<header class="${o.home ? '' : 'sub'}">${o.home ? '' : `<button class="back" aria-label="${esc(t('Back', '返回', '返回'))}" data-a="back">${icon('back')}</button>`}<h1>${esc(title)}</h1>${o.action || ''}</header><main class="stack">${body}</main>${bar ? `<div class="bar">${bar}</div>` : ''}` });

/* ---------- graphs ---------- */
let graphs = {};
function graph(id, title, d, money, axis, heading, foot) {
  graphs[id] = { d, axis }; const last = d.lines[0].length - 1, p = picks[id] ?? null, at = p ?? last;
  return card(title, `<div class="plot"><canvas class="graph" data-g="${id}" role="img" aria-label="${esc(title + '. ' + d.names.map((n, i) => n + ' ' + money(d.lines[i].at(-1))).join(', '))}"></canvas></div>${note(heading(at) + (p === null && last > 0 ? t('. Tap or drag the graph to look back.', '。點按或拖動圖表可查看之前。', '。点按或拖动图表可查看之前。') : ''))}<div class="two">${d.names.map((n, i) => `<div><i class="dot" style="background:${D.slotColour(d.slots[i], look() !== 'LIGHT')}"></i><span class="g">${esc(n)}</span><b class="amt">${esc(money(d.lines[i][at]))}</b></div>`).join('')}</div>${note(foot)}`, true);
}
const gameGraph = g => graph('game' + g.id, t('Net win or loss', '輸贏走勢', '输赢走势'), c.trackGame(g, String), n => t.native(g.rules, n), n => t.native(g.rules, n, false), i => i ? t('After hand ' + i, `第${i}鋪後`, `第${i}把后`) : g.opening ? t('Scores before using the app', '使用程式前的分數', '使用本应用前的分数') : t('Start', '開始', '开始'), t.graphNote(g));
function paintGraphs() {
  const cs = getComputedStyle(document.documentElement), v = k => cs.getPropertyValue(k).trim(), G = glass(), ink = { ink: v('--ink'), soft: G ? '#b9ccc8' : v('--soft'), grid: G ? '#2a4644' : v('--line'), surface: v('--plate'), dark: look() !== 'LIGHT' };
  document.querySelectorAll('canvas.graph').forEach(el => { const r = graphs[el.dataset.g], w = el.clientWidth, h = el.clientHeight, k = Math.min(devicePixelRatio || 1, 3); if (!r || !w) return; el.width = w * k; el.height = h * k; const x = el.getContext('2d'); x.scale(k, k); r.at = D.drawGraph(x, w, h, 1, r.d, ink, r.axis, picks[el.dataset.g] ?? null); });
}

/* ---------- screens ---------- */
const S = {
  home() {
    const titles = [t('Games', '牌局', '牌局'), t('Players', '戰績', '战绩'), t('Settings', '設定', '设置')];
    const bar = (tab === 0 && data.games.length ? big(t('New game', '開新局', '开新局'), 'new') : '') + `<nav class="tabs">${['list', 'user', 'gear'].map((k, i) => `<button class="tab"${i === tab ? ' aria-current="page"' : ''}${act('tab', i)}>${icon(k)}<span>${titles[i]}</span></button>`).join('')}</nav>`;
    return page(tab ? titles[tab] : t('Sparrow', '麻雀計分', '麻将计分'), [games, players, settings][tab](), bar, { home: true });
  },
  new(s) {
    const r = s.rules, names = s.names.map((n, i) => n.trim() || t('Player ' + (i + 1), '玩家' + (i + 1), '玩家' + (i + 1)));
    const twins = new Set(names).size < 4, off = s.late ? c.openingOff(s.opening, r) : 0;
    const bad = twins ? t('Two players have the same name. Give each a different one.', '有兩位玩家同名，請改用不同名稱。', '有两位玩家同名，请改用不同名称。') : off ? t('The scores so far don\u2019t add up yet.', '目前分數尚未平衡。', '目前分数尚未平衡。') : rulesProblem(r);
    const spare = [...new Set(data.games.flatMap(g => g.players))].filter(n => !s.names.includes(n)).slice(0, 12), empty = s.names.findIndex(n => !n.trim());
    return page(t('New game', '開新局', '开新局'),
      details(s, null)
      + card(t('Rules', '玩法', '玩法'), `<div class="stack" role="radiogroup" style="gap:8px">${c.SETS.map(k => `<button class="pickrow" role="radio" aria-checked="${k === r.set}"${act('set', k)}>${tile(t.ruleTile(k), 34, k === r.set ? 'red' : 'green')}<span><b>${t.rules(k)}</b><span class="note">${t(...NOTES[k])}</span></span></button>`).join('')}</div>`)
      + card(t('Players, in seat order', '玩家（按座位次序）', '玩家（按座位次序）'), P4.map(i => `<div class="r">${tile(WINDS[i], 34)}${field(i ? t(WINDS_EN[i], WINDS[i], WINDS_CN[i]) : t('East, first dealer', '東，起莊', '东，起庄'), s.names[i], 'name', { v: i, max: 16, hint: t('Player ' + (i + 1), '玩家' + (i + 1), '玩家' + (i + 1)) })}</div>`).join('') + (spare.length && empty >= 0 ? note(t('Played before', '曾經同枱', '以前一起打过')) + flow(spare.map(n => chip(n, false, 'fill', n)).join('')) : ''))
      + card('', toggle(t('Already playing?', '牌局已經開始？', '牌局已经开始？'), s.late, 'late') + note(t('Turn this on to enter the scores and round so far.', '開啟後可輸入目前分數及圈數。', '开启后可输入目前分数和圈数。')) + (s.late ? openingFields(r, names, s.opening) : ''), true)
      + card(t('Currency', '貨幣', '货币'), pick(c.CURRENCIES.map(x => [x.code, t.currency(x.code)]), r.currency, 'cur'))
      + rulesCard(r, s, false),
      note(bad, 'bad') + big(t('Start game', '開始', '开始'), 'start', !bad));
  },
  edit(s, g) {
    const r = s.rules, bad = rulesProblem(r), changed = editChanges(s, g), old = g.hands.some(h => h.rules);
    return page(t('Edit game', '修改牌局', '修改牌局'), details(s, g.id) + (g.ended ? '' :
      (old ? card(t('Some hands use earlier rules', '部分牌仍用舊細則', '部分牌仍用旧细则'), note(t('They were recorded before the last rule change. Work them out again with this game\u2019s saved rules?', '這些牌在上次更改細則前記錄。要用此牌局已儲存的細則重新計算嗎？', '这些牌在上次更改细则前记录。要用此牌局已保存的细则重新计算吗？')) + quiet(t('Update every hand', '更新所有牌', '更新所有牌'), 'unify')) : '')
      + (g.hands.length ? note(t('Rule changes apply to every hand recorded here, including past ones. ', '更改細則會套用至所有已記錄的牌，包括之前各鋪。', '更改细则会影响所有已记录的牌，包括之前的各把。') + (g.opening ? t('Scores from before using the app stay the same.', '使用程式前的分數不變。', '使用本应用前的分数不变。') : '')) : '')
      + rulesCard(r, s, true)
      + card(t('Currency', '貨幣', '货币'), pick(c.CURRENCIES.map(x => [x.code, t.currency(x.code)]), r.currency, 'relabel') + note(t('This changes the sign for the whole game. Amounts aren\u2019t converted.', '只會更改整場牌局的貨幣符號，金額不會換算。', '只会更改整场牌局的货币符号，金额不会换算。')))),
      note(bad, 'bad') + big(t('Save changes', '儲存修改', '保存修改'), 'saveEdit', !bad && changed.any));
  },
  opening(s, g) {
    const ok = !c.openingOff(s.opening, g.rules);
    return page(t('Scores so far', '目前分數', '目前分数'), card('', note(t('Enter how things stood before the first hand you recorded here. Hands already recorded are added on top.', '請輸入在此記錄第一鋪之前的情況，已記錄的各鋪會再加上去。', '请输入在此记录第一把之前的情况，已记录的各把会累加在上面。')) + openingFields(g.rules, g.players, s.opening), true),
      (ok ? '' : note(t('The scores so far don\u2019t add up yet.', '目前分數尚未平衡。', '目前分数尚未平衡。'), 'bad')) + big(t('Save', '儲存', '保存'), 'saveOpening', ok));
  },
  table(_, g) {
    const r = g.rules, s = c.replay(g), net = c.payouts(r, s), pointed = !cash(r);
    const seat = (i, mid) => { const n = s.scores[i], str = t.native(r, n, r.set !== 'RIICHI'), deal = i === s.dealer && !g.ended;
      return `<button class="seat ${mid ? 'mid' : ''}"${act('win', i)}${g.ended ? ' disabled' : ''} title="${esc(t('Record a win', '記錄食糊', '记录胡牌'))}">${gl()}<span class="w ${deal ? 'd' : ''}">${WINDS[(i - s.dealer + 4) % 4]}${deal ? `<span class="deal">${t('Dealer', '莊', '庄')}</span>` : ''}</span><span class="n">${esc(g.players[i])}</span><span class="s num ${str.length > 9 ? 'long' : ''} ${pointed ? '' : tone(n)}">${str}</span>${pointed ? `<span class="c num ${tone(net[i])}">${c.money(net[i], r.currency, true, true)}</span>` : ''}</button>`; };
    const full = s.turn >= (r.set === 'RIICHI' ? 8 : 16), any = g.hands.length > 0;
    const left = `<div class="seats">${seat(2)}${seat(3)}<div class="hub">${tile(WINDS[s.wind], 50, 'red')}<span>${t.round(r.set, s.wind, s.dealer)}</span>${s.streak ? `<small>${t.streak(r.set, s.streak)}</small>` : ''}${s.pot ? `<small>${t('Sticks ', '供託 ', '供托 ') + c.points(s.pot)}</small>` : ''}</div>${seat(1)}${seat(0, true)}</div><div>${note(t.under(g))}${note(g.ended ? t('This game is finished.', '牌局已完。', '牌局已结束。') : full ? t('That\u2019s a full game. Settle up, or tap a winner to keep playing.', '已打完一場。可以找數，或按贏家繼續。', '已打完一场。可以结算，或点赢家继续。') : t('Tap the winner to record a hand.', '誰食糊就按誰。', '谁胡牌就点谁。'))}</div>`
      + (any ? quiet(showGraph ? t('Hide graph', '隱藏走勢圖', '隐藏走势图') : t('Show win/loss graph', '顯示輸贏走勢圖', '显示输赢走势图'), 'graph') : '') + (showGraph && any ? gameGraph(g) : '');
    const at = x => `<span class="note">${t.short(x.wind, x.dealer)}</span>`;
    const hands = g.hands.map((h, i) => { const x = s.steps[i]; return `<button class="lite row-card"${act('hand', i)}${g.ended ? ' disabled' : ''}><div class="r top"><b class="g pre">${esc(t.describe(g, h, x.values))}</b>${at(x)}</div>${x.deltas.some(v => v) ? deltas(g, x.deltas) : ''}</button>`; }).reverse().join('');
    const o = g.opening, open = g.ended && !o ? '' : `<button class="lite row-card" data-a="openEdit"${g.ended ? ' disabled' : ''}><div class="r top"><b class="g">${o ? t('Scores before using the app', '使用程式前的分數', '使用本应用前的分数') : t('Joined late? Add scores so far', '中途加入？輸入目前分數', '中途加入？输入目前分数')}</b>${o ? at({ wind: Math.floor(o.turn / 4) % 4, dealer: o.turn % 4 }) : ''}</div>${o ? deltas(g, o.scores, r.set !== 'RIICHI') : ''}</button>`;
    const bar = g.ended ? `<div class="r">${quiet(t('Reopen game', '繼續牌局', '继续牌局'), 'reopen')}${quiet(t('Result', '結果', '结果'), 'settle')}</div>` : `<div class="r">${quiet(t('Draw', '流局', '流局'), 'draw')}${quiet(t('Penalty', '詐糊', '诈胡'), 'penalty')}${quiet(t('Undo', '還原', '撤销'), 'undo', { off: !any })}${quiet(t('Settle', '找數', '结算'), 'settle', { off: !any && !o })}</div>`;
    return page(t.title(g), `<div class="cols stack"><div class="stack">${left}</div><div class="stack">${hands}${open}</div></div>`, bar, { wide: true, action: quiet(t('Edit game', '修改牌局', '修改牌局'), 'editGame', { cls: 'fit' }) });
  },
  record(s, g) {
    const r = s.hand.rules || g.rules, h = withSticks(r.set, s.hand), n = s.index ?? g.hands.length, x = s.decided ? c.replay({ ...g, hands: [...g.hands.slice(0, n), h] }).steps.at(-1) : null, bad = recordProblem(s, g, h, r, x), w0 = h.wins[0];
    const title = h.type === 'WIN' ? t(g.players[w0.player] + ' wins', g.players[w0.player] + ' 食糊', g.players[w0.player] + ' 胡牌') : h.type === 'DRAW' ? t('Draw', '流局', '流局') : t('Penalty', '詐糊罰款', '诈胡罚款');
    let body = '';
    if (h.type === 'WIN') {
      body = howCard(g, s, h, r);
      if (s.decided) { if (h.wins.length > 1) body += card(t('Whose hand?', '哪位的牌？', '哪位的牌？'), pick(h.wins.map((w, i) => [i, g.players[w.player]]), s.tab, 'whose')); body += handCard(r, h.wins[s.tab], h.discarder === null); if (r.set === 'RIICHI') body += sticksCard(g, h); }
    } else if (h.type === 'DRAW') body = r.set === 'RIICHI' ? card(t('Who was ready (tenpai)?', '誰聽牌？', '谁听牌？'), (h.abortive ? '' : flow(P4.map(i => chip(g.players[i], h.tenpai.includes(i), 'tenpai', i)).join(''))) + toggle(t('Abortive draw: no payments, dealer stays', '途中流局（不罰符，連莊）', '途中流局（不罚符，连庄）'), h.abortive, 'abortive')) + sticksCard(g, h) : card('', note(t('Nobody won this hand.', '此鋪無人食糊。', '这把没人胡牌。')));
    else body = card(t('Who pays?', '誰受罰？', '谁受罚？'), pick(P4.map(i => [i, g.players[i]]), h.offender, 'offender') + numField(cash(r) ? t('Paid to each other player', '每家賠', '每家赔') : t('Points to each other player', '每家賠（分）', '每家赔（分）'), h.penaltyEach, 'penaltyEach', cash(r) ? g.rules.currency : null) + note(t('The deal doesn\u2019t change after a penalty.', '罰款後莊家不變。', '罚款后庄家不变。')));
    let bar = '';
    if (x && (h.type !== 'WIN' || !bad)) {
      const extra = r.set === 'TW' && r.dealerTai && (h.discarder === null || h.discarder === x.dealer || h.wins.some(w => w.player === x.dealer)) ? 1 + 2 * x.streak : 0;
      if (h.type === 'WIN') bar += `<b style="font-size:18px;padding:0 4px">${esc(x.values.map(v => t.value(r, v)).join(' + ') + (extra ? t(` (dealer adds ${extra})`, `（莊家另加${extra}台）`, `（庄家另加${extra}台）`) : ''))}</b>`;
      bar += `<div style="padding:0 4px">${deltas(g, x.deltas)}</div>`;
    }
    return page(title, body, bar + note(bad) + big(s.index === null ? t('Save hand', '記錄', '记录') : t('Save changes', '儲存修改', '保存修改'), 'saveHand', !bad), { action: s.index === null ? '' : `<button class="txt danger" data-a="askRemove">${t('Delete', '刪除', '删除')}</button>` });
  },
  settle(_, g) {
    const r = g.rules, s = c.replay(g), net = c.payouts(r, s), pays = c.settle(net);
    return page(g.ended ? t('Result', '結果', '结果') : t('Settle up', '找數', '结算'),
      card(g.name, note(t.rules(r.set) + t(', ', '，', '，') + t.date(g)) + c.ranking(net).map((p, i) => `<div class="r"><span class="num zz" style="width:24px;font-size:18px">${i + 1}</span><span class="g"><b style="font-size:18px;font-weight:600">${esc(g.players[p])}</b>${cash(r) ? '' : note(t(c.points(s.scores[p]) + ' points', c.points(s.scores[p]) + '分', c.points(s.scores[p]) + '分'))}</span><span style="font-size:20px">${amt(c.money(net[p], r.currency, true), net[p])}</span></div>`).join('') + (r.set === 'RIICHI' ? note(t('Money includes the placement bonus. First place also takes the return-point bonus.', '金額已包括順位馬，頭名另得返點差額。', '金额已包括顺位马，第一名另得返点差额。')) : ''))
      + card(t('Who pays whom', '誰找數給誰', '谁付给谁'), pays.length ? pays.map(p => `<div class="r"><span class="g">${esc(t(`${g.players[p.from]} pays ${g.players[p.to]}`, `${g.players[p.from]} 付給 ${g.players[p.to]}`, `${g.players[p.from]} 付给 ${g.players[p.to]}`))}</span><b class="amt" style="font-size:18px">${c.money(p.amount, r.currency)}</b></div>`).join('') : note(t('Everyone is even.', '打和，不用找數。', '打平，无需结算。')))
      + (g.hands.length ? gameGraph(g) : '') + quiet(t('Delete game', '刪除牌局', '删除牌局'), 'askDelete', { cls: 'danger' }),
      `<div class="r">${big(t('Share', '分享', '分享'), 'share')}${big(t('Export', '匯出', '导出'), 'export')}</div>` + (g.ended ? quiet(t('Reopen game', '繼續牌局', '继续牌局'), 'reopenBack') : quiet(t('Finish game', '完場', '结束牌局'), 'finish')));
  },
};
function games() {
  if (!data.games.length) return card('', `<div class="r" style="justify-content:center;padding:14px 0">${tile('東', 52)}${tile('中', 52, 'red')}${tile('發', 52, 'green')}${tile('北', 52)}</div><p class="lead">${t('Four players, one table', '四人一枱，計算清楚', '四人一桌，算得清楚')}</p>${note(t('Start a game, then tap whoever wins each hand. The app works out who pays what.', '開局後，每鋪誰食糊就按誰，程式會計算每人輸贏。', '开局后，每把谁胡牌就点谁，应用会算好每人的输赢。'))}${big(t('Start a game', '開局', '开局'), 'new')}`) + installCard();
  return [...data.games].sort((a, b) => c.sortDay(a) < c.sortDay(b) ? 1 : c.sortDay(a) > c.sortDay(b) ? -1 : b.id - a.id).map(g => {
    const s = c.replay(g), net = c.payouts(g.rules, s);
    return `<button class="lite row-card" id="g${g.id}"${act('openGame', g.id)}><div class="r">${tile(t.ruleTile(g.rules.set), 32)}<span class="g" style="padding:0 4px"><b style="font-weight:600">${esc(t.title(g))}</b><br><span class="note">${esc(t.under(g))}</span></span><span class="note">${g.ended ? t('Finished', '已完', '已结束') : t.round(g.rules.set, s.wind, s.dealer)}</span></div><div class="two">${P4.map(p => `<div><span class="g">${esc(g.players[p])}</span>${amt(c.money(net[p], g.rules.currency, true, true), net[p])}</div>`).join('')}</div></button>`;
  }).join('');
}
function players() {
  const shown = data.games.filter(g => !filter || g.rules.set === filter), table = c.stats(shown); let out = '';
  if (data.games.some(g => g.hands.length || g.opening)) out += pick([[null, t('All rules', '全部', '全部')], ...c.SETS.map(s => [s, t.rules(s)])], filter, 'filter');
  if (!table.length) out += card('', note(t('Record a hand and each player\u2019s totals will show here. Players are matched by name.', '記錄一鋪牌後，每位玩家的戰績會在此顯示，並以名稱識別。', '记录一把牌后，这里会显示每位玩家的战绩，同名视为同一人。')));
  for (const code of new Set(data.games.map(g => g.rules.currency))) {
    const d = c.trackGames(data.games, shown, code, g => g ? t.dayShort(g) : ''); if (!d) continue; const many = new Set(data.games.flatMap(g => g.players)).size > c.MAX_LINES;
    out += graph('all' + code, t('Net win or loss by game', '各場輸贏走勢', '各场输赢走势') + ` (${c.symbol(code)})`, d, n => c.money(n, code, true, true), n => c.money(n, code, false, true), i => i ? t(`After game ${i}, ${d.labels[i]}`, `第${i}場後，${d.labels[i]}`, `第${i}场后，${d.labels[i]}`) : t('Start', '開始', '开始'), many ? t(`Shows the ${c.MAX_LINES} players with the most games.`, `顯示場數最多的${c.MAX_LINES}位玩家。`, `显示场数最多的${c.MAX_LINES}位玩家。`) : '');
  }
  const pct = (n, of) => of ? Math.round(n * 100 / of) + '%' : '0%', line = (a, b) => `<div class="r top"><span class="g note">${a}</span><span class="num pre" style="font-size:14px;text-align:right">${esc(b)}</span></div>`;
  return out + table.map(s => card('', `<div class="r top"><b class="g" style="font-size:18px;font-weight:600">${esc(s.name)}</b><span style="font-size:19px;text-align:right">${Object.entries(s.net).map(([k, n]) => `<div>${amt(c.money(n, k, true), n)}</div>`).join('')}</span></div><div class="stack" style="gap:6px">${line(t('Games, hands', '場數、鋪數', '场数、把数'), `${s.games}, ${s.hands}`)}${line(t('Hands won', '食糊率', '胡牌率'), `${s.wins} (${pct(s.wins, s.hands)})`)}${line(t('Won by self-draw', '自摸佔食糊', '自摸占胡牌'), `${s.selfDraws} (${pct(s.selfDraws, s.wins)})`)}${line(t('Discarded the winning tile', '出銃率', '点炮率'), `${s.dealIns} (${pct(s.dealIns, s.hands)})`)}${Object.keys(s.best).length ? line(t('Biggest hand', '最大牌', '最大牌'), c.SETS.filter(k => k in s.best).map(k => t.amount(k, s.best[k])).join('\n')) : ''}</div>`, true)).join('');
}
function installCard() {
  if (standalone()) return ''; const mac = /Macintosh/.test(navigator.userAgent) && !isIOS && /Safari/.test(navigator.userAgent) && !/Chrome|Chromium|Edg/.test(navigator.userAgent);
  const how = isIOS ? t('In Safari, tap the Share button, then Add to Home Screen. Do this before your first game: the Home Screen app keeps its own scores, and Safari may clear a website\u2019s data after a week without use.', '在 Safari 按分享按鈕，再選「加入主畫面」。請在第一場牌局前完成：主畫面版本會另外儲存紀錄，而 Safari 可能清除一星期未使用的網站資料。', '在 Safari 点“分享”按钮，再选“添加到主屏幕”。请在第一场牌局前完成：主屏幕版本会单独保存记录，而且 Safari 可能会清除一周未使用的网站数据。')
    : mac ? t('In Safari, choose File, then Add to Dock.', '在 Safari 選「檔案」，再選「加入 Dock」。', '在 Safari 选择“文件”，再选“添加到程序坞”。') : t('In Chrome or Edge, use the install button in the address bar, or Install in the browser menu.', '在 Chrome 或 Edge，按網址列的安裝按鈕，或在瀏覽器選單選安裝。', '在 Chrome 或 Edge，点地址栏的安装按钮，或在浏览器菜单中选择安装。');
  return card(t('Install Sparrow', '安裝麻雀計分', '安装麻将计分'), note(t('It then opens like an app and works offline. ', '安裝後可像程式般開啟，並可離線使用。', '安装后可像应用一样打开，也能离线使用。') + (install ? '' : how)) + (install ? big(t('Install', '安裝', '安装'), 'install') : ''));
}
const settings = () => card(t('Language', '語言', '语言'), pick([['EN', 'English'], ['HANT', '繁體中文'], ['HANS', '简体中文']], lang(), 'lang')) + card(t('Appearance', '外觀', '外观'), pick([['LIGHT', t('Light', '淺色', '浅色')], ['DARK', t('Dark', '深色', '深色')], ['GLASS', t('Liquid Glass', '液態玻璃', '液态玻璃')]], look(), 'look'))
  + card(t('Currency', '貨幣', '货币'), pick(c.CURRENCIES.map(x => [x.code, t.currency(x.code)]), data.currency, 'currency') + note(t('Used for new games. Games already started keep their own currency.', '用於新牌局，已開始的牌局不受影響。', '用于新牌局，已开始的牌局不受影响。')))
  + card(t('Backup', '備份', '备份'), note(t('Scores are saved in this browser only, and clearing its data deletes them. A backup also works in the Sparrow Android app.', '紀錄只儲存於此瀏覽器，清除瀏覽資料會一併刪除。備份檔案亦可在 Android 版使用。', '记录只保存于此浏览器，清除浏览数据会一并删除。备份文件也可在 Android 版使用。')) + `<div class="r">${quiet(t('Save backup', '儲存備份', '保存备份'), 'backup', { off: !data.games.length })}${quiet(t('Restore', '還原備份', '恢复备份'), 'restore')}</div>`)
  + installCard() + `<p class="note"><a href="https://github.com/henrywyto/sparrow" style="color:inherit" rel="noopener">${t('Source code and licences', '原始碼及授權', '源代码和许可')}</a></p>`;

const details = (s, started) => card(t('Name and date', '名稱及日期', '名称和日期'), field(t('Game name (optional)', '牌局名稱（可留空）', '牌局名称（可留空）'), s.name, 'gname', { max: 40 }) + field(t('Date', '日期', '日期'), s.day || c.localDay(started ?? Date.now()), 'gday', { type: 'date' }));
function rulesProblem(r) {
  if (r.set === 'HK') { for (let f = r.minFaan; f <= r.limitFaan; f++) if (!r.table[f]) return t('Every faan needs an amount above zero.', '每個番數的金額都必須大於零。', '每个番数的金额都必须大于零。'); }
  return !cash(r) && !r.rate ? t('Set what the points are worth.', '請設定分數兌換金額。', '请设置分数兑换金额。') : '';
}
const stakeOf = r => { for (const x of c.CURRENCIES.flatMap(y => c.hkStakes(y.code))) for (const half of [true, false]) if (String(c.hkTable(x, half)) === String(r.table)) return { x, half }; return null; };
function rulesCard(r, s, inGame) {
  const cur = r.currency, title = t('Stakes and options', '注碼及細則', '底注和细则'), stays = toggle(t('Dealer stays after a draw', '流局連莊', '流局连庄'), r.stayOnDraw, 'r.stayOnDraw'); let b = '';
  if (r.set === 'HK') {
    const named = { 25: t('Quarter (二五雞)', '二五雞', '二五鸡'), 50: t('Half (五一)', '五一', '五一'), 100: t('One-two (一二蚊)', '一二蚊', '一二蚊') }, found = stakeOf(r), three = x => c.money(c.hkTable(x, true)[3], cur);
    b = pick(c.hkStakes(cur).map(x => [x, cur === 'HKD' ? named[x] : t(three(x) + ' at 3 faan', '3番 ' + three(x), '3番 ' + three(x))]), found?.x, 'stake') + pick([[true, t('Slower rise after 4 faan (半辣上)', '半辣上', '半辣上')], [false, t('Double every faan (辣辣上)', '辣辣上', '辣辣上')]], found?.half, 'half')
      + step(t('Minimum to win', '起糊', '起胡'), r.minFaan, 0, Math.min(8, r.limitFaan), 'r.minFaan', n => t.amount('HK', n)) + step(t('Limit', '封頂（爆棚）', '封顶'), r.limitFaan, Math.max(5, r.minFaan), 13, 'r.limitFaan', n => t.amount('HK', n)) + h2(t('What the discarder pays', '出銃所付金額', '点炮者付的金额'));
    const list = []; for (let f = r.minFaan; f <= r.limitFaan; f++) list.push(f);
    b += `<div class="two" style="gap:10px 14px">${list.map(f => s.amounts ? numField(t.amount('HK', f), r.table[f], 'faan', cur, { v: f }) : `<div><span class="g note">${t.amount('HK', f)}</span><b class="num" style="font-weight:500">${c.money(r.table[f], cur)}</b></div>`).join('')}</div>` + quiet(s.amounts ? t('Done editing', '完成', '完成') : t('Edit amounts', '自訂金額', '自定义金额'), 'amounts');
    const eg = Math.min(8, r.limitFaan), share = c.money(c.hkSelfDrawShare(r, eg), cur);
    b += h2(t('Self-draw', '自摸', '自摸')) + pick([[true, t('Split between three', '金額三家平分', '金额三家平分')], [false, t('Each pays half', '三家各付一半', '三家各付一半')]], r.splitThree, 'r.splitThree') + note(t(`A self-draw adds 1 faan. At ${eg} faan in total, each of the other three pays ${share}.`, `自摸加1番。合共${eg}番時，三家各付 ${share}。`, `自摸加1番。合计${eg}番时，三家各付 ${share}。`))
      + h2(t('Round each share to', '每份調整至最接近', '每份取整到')) + pick(c.roundings(cur).map(x => [x, c.money(x, cur)]), r.roundTo, 'r.roundTo') + stays;
  } else if (r.set === 'TW') b = `<div class="r">${numField(t('Base', '底', '底'), r.twBase, 'r.twBase', cur)}${numField(t('Each tai', '每台', '每台'), r.twTai, 'r.twTai', cur)}</div>` + note(t('The discarder pays in full. On a self-draw each of the other three pays base plus tai, with 1 tai added.', '出銃者獨付。自摸加1台，三家各付底加台。', '点炮者一人付。自摸加1台，三家各付底加台。')) + toggle(t('Add dealer tai (1, plus 2 for each repeat)', '計莊家台（連N拉N）', '计庄家台（连N拉N）'), r.dealerTai, 'r.dealerTai') + stays;
  else if (r.set === 'RIICHI') b = numField(t('Worth of 1,000 points', '每1,000點', '每1,000点'), r.rate, 'r.rate', cur) + (inGame ? '' : h2(t('Starting and return points', '原點及返點', '原点和返点')) + pick([[25000, 30000], [25000, 25000], [30000, 30000]].map(x => [x.join(), x.map(n => c.points(n)).join(' / ')]), r.start + ',' + r.ret, 'startRet')) + h2(t('Placement bonus (uma)', '順位馬', '顺位马')) + pick([[0, 0], [5, 10], [10, 20], [10, 30]].map(x => [x.join(), x[1] ? x.join('\u2013') : t('None', '無', '无')]), r.umaLow + ',' + r.umaHigh, 'uma');
  else b = numField(t('Worth of 1 point', '每分', '每分'), r.rate, 'r.rate', cur) + note(t('Each loser pays 8 points. The discarder, or everyone on a self-draw, also pays the value of the hand. The deal passes every hand.', '輸家各付底分8分；出銃者（或自摸時三家）另付和牌分數。每鋪過莊。', '输家各付底分8分；点炮者（或自摸时三家）另付和牌分数。每把换庄。'));
  return card(title, b, true);
}
function openingFields(r, names, o) {
  const riichi = r.set === 'RIICHI', off = c.openingOff(o, r), gap = t.native(r, Math.abs(off), false), s = top();
  const row = i => { const minus = s.minus[i]; return `<div class="r" style="align-items:flex-end"><button class="round" style="margin-bottom:2px" aria-label="${esc(minus ? t(names[i] + ' is losing. Switch to winning', names[i] + ' 輸，切換至贏', names[i] + ' 输，切换至赢') : t(names[i] + ' is winning. Switch to losing', names[i] + ' 贏，切換至輸', names[i] + ' 赢，切换至输'))}"${act('flip', i)}>${minus ? '\u2212' : '+'}</button>${numField(names[i], Math.abs(o.scores[i]), 'score', cash(r) ? r.currency : null, { v: i })}</div>`; };
  return h2(cash(r) ? t('Won or lost so far', '目前輸贏', '目前输赢') : t('Points so far', '目前分數', '目前分数')) + (riichi ? '' : note(t('Tap + or \u2212 to switch between winning and losing.', '按 + 或 \u2212 切換贏或輸。', '点 + 或 \u2212 切换赢或输。'))) + P4.map(row).join('')
    + (off ? note(off > 0 ? t(`The total is ${gap} too high. Correct a score, or pick a player to take the difference.`, `總數多了 ${gap}。請修正分數，或選一位玩家補足差額。`, `总数多了 ${gap}。请修正分数，或选一位玩家补足差额。`) : t(`The total is ${gap} too low. Correct a score, or pick a player to take the difference.`, `總數少了 ${gap}。請修正分數，或選一位玩家補足差額。`, `总数少了 ${gap}。请修正分数，或选一位玩家补足差额。`)) + flow(P4.map(i => chip(t('Adjust ' + names[i], '調整 ' + names[i], '调整 ' + names[i]), false, 'adjust', i)).join('')) : '')
    + h2(t('Round now', '現時圈數', '当前圈数')) + pick(P4.map(i => [i, t(WINDS_EN[i], WINDS[i] + (riichi ? '場' : '圈'), WINDS_CN[i] + (riichi ? '场' : '圈'))]), Math.floor(o.turn / 4) % 4, 'oWind') + h2(t('Dealer now', '現時莊家', '当前庄家')) + pick(P4.map(i => [i, names[i]]), o.turn % 4, 'oDealer')
    + (r.set === 'MCR' ? '' : step(riichi ? t('Honba', '本場', '本场') : t('Times the dealer has stayed', '連莊次數', '连庄次数'), o.streak, 0, 30, 'oStreak')) + (riichi ? step(t('Riichi sticks on the table', '供託立直棒', '供托立直棒'), o.pot / 1000, 0, 20, 'oPot') : '');
}

/* ---------- recording a hand ---------- */
const RI = ['立直', '雙立直'];
const withSticks = (set, h) => set !== 'RIICHI' || h.type !== 'WIN' ? h : { ...h, riichi: P4.filter(p => { const w = h.wins.find(x => x.player === p && x.byPattern); return w ? !w.open && RI.some(k => w.picks[k]) : h.riichi.includes(p); }) };
function recordProblem(s, g, h, r, x) {
  if (!s.decided) return t('Choose how it was won.', '請選擇自摸或出銃。', '请选择自摸或点炮。'); if (h.type === 'PENALTY' && !h.penaltyEach) return t('Enter an amount.', '請輸入金額。', '请输入金额。'); if (h.type !== 'WIN') return '';
  const i = x.values.findIndex(v => v.problem); if (i < 0) return ''; const p = x.values[i].problem, need = t.amount(r.set, r.set === 'HK' ? r.minFaan : 8);
  return (h.wins.length > 1 ? g.players[h.wins[i].player] + t(': ', '：', '：') : '') + (p === 'BELOW_MINIMUM' ? t(`The hand needs at least ${need}.`, `最少要${need}才可食糊。`, `至少要${need}才能胡牌。`) : p === 'NO_YAKU' ? t('The hand needs a yaku. Dora don\u2019t count as one.', '最少要一個役，寶牌不計。', '至少要一个役，宝牌不算。') : t('Enter the han.', '請輸入翻數。', '请输入番数。'));
}
function howCard(g, s, h, r) {
  const others = [1, 2, 3].map(i => (h.wins[0].player + i) % 4), n = g.players, self = s.decided && h.discarder === null;
  let b = flow([chip(t('Self-draw', '自摸', '自摸'), self, 'from', 'self', { radio: true }), ...others.map(i => chip(t(n[i] + ' discarded', n[i] + ' 出銃', n[i] + ' 点炮'), s.decided && h.discarder === i, 'from', i, { radio: true }))].join(''), 'radiogroup');
  if (s.decided && !self && r.set !== 'MCR') b += note(t('Did anyone else win on this tile?', '還有其他人同時食糊嗎？', '还有其他人同时胡牌吗？')) + flow(others.filter(i => i !== h.discarder).map(i => chip(n[i], h.wins.some(w => w.player === i), 'also', i)).join(''));
  if (self && cash(r)) b += note(t('Does one player pay for everyone?', '有人包自摸嗎？', '有人包自摸吗？')) + pick([[null, t('No', '沒有', '没有')], ...others.map(i => [i, n[i]])], h.liable, 'liable');
  return card(t('How was it won?', '如何食糊？', '怎么胡的？'), b);
}
const sticksCard = (g, h) => card(t('Who declared riichi?', '誰立直？', '谁立直？'), flow(P4.map(i => chip(g.players[i], h.riichi.includes(i), 'stick', i)).join('')));
function handCard(r, w, self) {
  const set = r.set, v = c.evaluate(r, w, self), riichi = set === 'RIICHI', unit = { MCR: '分', TW: '台', RIICHI: '翻', HK: '番' }[set], nums = (l, val, a) => pick(l.map(n => [n, String(n)]), val, a);
  const fu = () => h2(t('Fu', '符', '符')) + nums([...(self ? [20] : []), 25, 30, 40, 50, 60, 70, 80, 90, 100, 110], w.fu, 'w.fu'), range = (a, b) => Array.from({ length: b - a + 1 }, (_, i) => a + i);
  let b = pick([[true, t('Tick patterns', '選牌型', '选牌型')], [false, t('Type the total', `直接輸入${unit}數`, `直接输入${riichi ? '番' : unit}数`)]], w.byPattern, 'mode');
  if (self) b += note(set === 'HK' ? t('Leave out the self-draw. 1 faan is added for you.', '不用計自摸，程式會自動加1番。', '不用计自摸，应用会自动加1番。') : set === 'TW' ? t('Leave out self-draw and dealer tai. They are added for you.', '不用計自摸及莊家台，程式會自動加。', '不用计自摸和庄家台，应用会自动加。') : w.byPattern ? t('Self-draw is counted for you.', '自摸會自動計算。', '自摸会自动计算。') : t('Include everything in the total.', '請輸入總數（包括自摸）。', '请输入总数（包括自摸）。'));
  else if (set === 'TW' && r.dealerTai) b += note(t('Leave out dealer tai. They are added for you.', '不用計莊家台，程式會自動加。', '不用计庄家台，应用会自动加。'));
  if (!w.byPattern) {
    if (riichi) { b += pick([[0, t('Han and fu', '翻符', '番符')], [1, t('Yakuman', '役滿', '役满')], [2, t('2× yakuman', '兩倍役滿', '两倍役满')]], w.yakuman, 'w.yakuman'); if (!w.yakuman) b += nums(range(1, 13), w.total, 'w.total') + (w.total < 5 ? fu() : ''); }
    else if (set === 'HK') b += nums(range(Math.max(0, r.minFaan - (self ? 1 : 0)), r.limitFaan), w.total, 'w.total'); else b += numField(set === 'TW' ? t('Tai', '台數', '台数') : t('Points', '分數', '分数'), w.total, 'w.total', null);
  } else {
    if (riichi) b += toggle(t('Open hand (called tiles)', '副露（有鳴牌）', '副露（有鸣牌）'), w.open, 'w.open');
    const all = c.patternsFor(set).filter(p => c.usable(p, self, riichi && w.open)), groups = new Map(); if (all.some(p => p.max > 1)) b += note(t('Tap a ticked pattern again to count it twice, if it can repeat.', '可重複的牌型，再按一次會多計一次。', '可重复的牌型，再点一次会多计一次。'));
    all.forEach(p => { const k = p.yakuman ? 1000 : c.patternValue(p, riichi && w.open); groups.set(k, [...(groups.get(k) || []), p]); });
    b += [...groups].sort((x, y) => x[0] - y[0]).map(([k, l]) => h2(k === 1000 ? t('Yakuman', '役滿', '役满') : t.amount(set, k)) + flow(l.map(p => { const n = w.picks[p.zh] || 0; return chip(t(p.en, p.zh, p.cn), n > 0, 'pattern', p.zh, { off: c.blocked(set, w.picks, p.zh), tail: n > 1 ? '×' + n : '' }); }).join(''))).join('');
    b += step({ HK: t('Extra faan (house rules)', '其他番數', '其他番数'), TW: t('Extra tai (house rules)', '其他台數', '其他台数'), RIICHI: t('Dora, including red fives', '寶牌（包括赤牌）', '宝牌（包括赤宝牌）'), MCR: t('Flowers', '花牌', '花牌') }[set], w.extra, 0, set === 'MCR' ? 8 : 20, 'w.extra');
    if (riichi && !v.yakuman && v.n < 5) b += ('七對子' in w.picks || '平和' in w.picks) && !w.open ? note(t(v.fu + ' fu, set by the pattern', v.fu + '符（由牌型決定）', v.fu + '符（由牌型决定）')) : fu();
  }
  return card('', b, true);
}
function editChanges(s, g) { const rules = !g.ended && !c.sameRules(s.rules, g.rules), info = s.name.trim() !== g.name || s.day !== g.day; return { rules, info, any: rules || info }; }

/* ---------- drawing the page ---------- */
const top = () => stack.at(-1);
function morph(a, b) {
  const old = [...a.childNodes], now = [...b.childNodes];
  now.forEach((n, i) => {
    const o = old[i]; if (!o) { a.appendChild(n); return; }
    if (o.nodeType !== n.nodeType || o.nodeName !== n.nodeName || o.id !== n.id || o.className !== n.className && n.nodeName === 'SECTION') { a.replaceChild(n, o); return; }
    if (o.nodeType === 3) { if (o.data !== n.data) o.data = n.data; return; }
    for (const x of [...o.attributes]) if (!n.hasAttribute(x.name) && !(o.nodeName === 'CANVAS' && /^(width|height)$/.test(x.name))) o.removeAttribute(x.name);
    for (const x of n.attributes) if (o.getAttribute(x.name) !== x.value) o.setAttribute(x.name, x.value);
    if (o.nodeName === 'INPUT') { const v = n.getAttribute('value') ?? ''; if (o !== document.activeElement && o.value !== v) o.value = v; } else morph(o, n);
  });
  for (let i = now.length; i < old.length; i++) old[i].remove();
}
let shown = null;
function render() {
  const s = top(), g = s.id === undefined ? null : game(s.id); if (s.id !== undefined && !g) { stack = [{ t: 'home' }]; render(); return; }
  const r = document.documentElement; r.dataset.look = look(); r.lang = TAGS[lang()]; document.querySelector('meta[name=theme-color]').content = { LIGHT: '#e9f0ec', DARK: '#0d1512', GLASS: '#0a4a40' }[look()]; document.title = t('Sparrow', '麻雀計分', '麻将计分');
  graphs = {}; const p = S[s.t](s, g), box = document.createElement('div'); box.innerHTML = p.html; app.className = p.wide ? 'wide' : '';
  const same = shown === s && (s.t !== 'home' || app.dataset.tab == tab); if (same) morph(app, box); else { app.replaceChildren(...box.childNodes); app.dataset.tab = tab; scrollTo(0, s.y || 0); if (shown) { const h = app.querySelector('h1'); h.tabIndex = -1; h.style.outline = 'none'; h.focus({ preventScroll: true }); } } shown = s;
  const bar = app.querySelector('.bar'); r.style.setProperty('--bar', (bar ? bar.offsetHeight : 0) + 'px'); setGlass(glass()); paintGraphs(); refresh();
}
const watch = new ResizeObserver(() => { paintGraphs(); refresh(); const b = app.querySelector('.bar'); if (b) document.documentElement.style.setProperty('--bar', b.offsetHeight + 'px'); }); watch.observe(app);

/* The browser's Back button and the iPhone's edge swipe go back a screen: one spare history entry stands for "somewhere inside". */
let guard = false, skip = 0;
function go(s) { top().y = scrollY; stack.push(s); if (!guard) { guard = true; history.pushState({ in: 1 }, ''); } render(); }
function back(n = 1) { while (n-- > 0 && stack.length > 1) stack.pop(); if (stack.length === 1 && guard) { guard = false; skip++; history.back(); } render(); }
const home = () => back(99);
addEventListener('popstate', () => { if (skip) { skip--; return; } if (dlg.open) closeModal(); guard = false; if (stack.length > 1) { stack.pop(); if (stack.length > 1) { guard = true; history.pushState({ in: 1 }, ''); } render(); } });

let toastTimer = 0;
function toast(s, ms = 4000, label, fn) { toastBox.textContent = s; if (label) { const b = document.createElement('button'); b.textContent = label; b.onclick = fn; toastBox.append(b); } toastBox.classList.add('on'); clearTimeout(toastTimer); if (ms) toastTimer = setTimeout(() => toastBox.classList.remove('on'), ms); }
function closeModal() { modal = null; dlg.close(); }
function ask(title, body, yes, fn) { modal = () => `<h2>${esc(title)}</h2><p class="pre">${esc(body)}</p><div class="end"><button class="txt" data-a="close">${t('Cancel', '取消', '取消')}</button><button class="txt danger" data-a="yes">${esc(yes)}</button></div>`; modal.fn = fn; showModal(); }
function showModal() { const b = document.createElement('div'); b.innerHTML = modal(); if (dlg.open) morph(dlg, b); else { dlg.replaceChildren(...b.childNodes); dlg.showModal(); } }
dlg.addEventListener('close', () => { modal = null; }); dlg.addEventListener('click', e => { if (e.target === dlg) closeModal(); });

/* ---------- files ---------- */
const fileName = (g, ext) => ((g.name || 'mahjong').replace(/[^\p{L}\p{N} ._-]/gu, '').trim() || 'mahjong') + ' ' + c.sortDay(g) + '.' + ext;
async function send(blob, name, share) { // the share sheet where there is one, otherwise a download. On iPhone the sheet also saves to Files
  const f = new File([blob], name, { type: blob.type });
  if ((share || isIOS) && navigator.canShare?.({ files: [f] })) { try { await navigator.share({ files: [f] }); return; } catch (e) { if (e.name === 'AbortError') return; } }
  const a = document.createElement('a'); a.href = URL.createObjectURL(blob); a.download = name; document.body.append(a); a.click(); a.remove(); setTimeout(() => URL.revokeObjectURL(a.href), 60000); toast(t('Saved to your downloads', '已儲存至下載項目', '已保存到下载文件夹'));
}
function sending(exporting) {
  modal = () => `<h2>${exporting ? t('Export result', '匯出結果', '导出结果') : t('Share result', '分享結果', '分享结果')}</h2><div class="stack">${note(t('The final result is always included. Add:', '必定包括最終結果。另加：', '一定包含最终结果。另加：'))}${tick(t('Round breakdown', '各鋪詳情', '每把详情'), parts.rounds, 'pRounds')}${tick(t('Result graph', '輸贏走勢圖', '输赢走势图'), parts.graph, 'pGraph')}${exporting ? h2(t('Save as', '儲存為', '保存为')) + pick([[true, 'PDF'], [false, t('Picture', '圖片', '图片')]], pdf, 'pPdf') : ''}</div><div class="end"><button class="txt" data-a="close">${t('Cancel', '取消', '取消')}</button><button class="txt"${act('send', exporting)}>${exporting ? t('Export', '匯出', '导出') : t('Share', '分享', '分享')}</button></div>`;
  showModal();
}
async function doSend(exporting) {
  const g = game(top().id), asPdf = exporting && pdf, p = { ...parts }; closeModal();
  try { await send(asPdf ? await D.resultPdf(g, t, p) : await D.resultPicture(g, t, p), fileName(g, asPdf ? 'pdf' : 'png'), !exporting); } catch (e) { console.error(e); toast(t('That didn\u2019t work. Try again with fewer parts ticked.', '未能完成，請減少選項再試。', '未能完成，请少选几项再试。')); }
}
function restore() {
  const i = document.createElement('input'); i.type = 'file'; i.accept = '.json,application/json'; i.id = 'restoreFile'; i.hidden = true; document.body.append(i);
  i.onchange = async () => { try { const b = c.readBackup(await i.files[0].text()), m = c.merge(data, b), n = m.games.filter(g => !data.games.includes(g)).length; save(m); render(); toast(n ? t('Games added or updated: ' + n, `已新增或更新${n}場牌局`, `已新增或更新${n}场牌局`) : t('Nothing new in this backup', '備份內沒有新牌局', '备份内没有新牌局')); } catch (e) { toast(t('This isn\u2019t a Sparrow backup.', '這不是有效的備份檔案。', '这不是有效的备份文件。')); } i.remove(); };
  i.addEventListener('cancel', () => i.remove()); i.click();
}

/* ---------- actions ---------- */
const rulesFor = (set, cur = data.currency) => { const l = data.lastRules[set]; return l ? l.currency === cur ? l : c.withStakesFor(l, cur) : c.defaultRules(set, cur); };
const setHand = f => { const s = top(), r = s.hand.rules || game(s.id).rules, h = withSticks(r.set, s.hand); s.hand = { ...h, ...f(h) }; };
const setWin = f => { const s = top(); setHand(h => ({ wins: h.wins.map((w, i) => i === s.tab ? { ...w, ...f(w) } : w) })); };
const setOpen = f => { const s = top(); s.opening = { ...s.opening, ...f(s.opening) }; s.opening.scores.forEach((v, i) => { if (v) s.minus[i] = v < 0; }); };
const freshMinus = o => o.scores.map(v => v < 0), flip = (l, i) => l.includes(i) ? l.filter(x => x !== i) : [...l, i];
const put = h => { const s = top(); update(s.id, g => ({ ...g, hands: s.index === null || s.index === undefined ? [...g.hands, { ...h, time: Date.now() }] : g.hands.map((x, i) => i === s.index ? h : x) })); };
const recalc = (g, rules) => ({ ...g, rules, hands: g.hands.map(h => ({ ...h, rules: null })) });
const record = (hand, index, decided) => go({ t: 'record', id: top().id, hand, index, decided, tab: 0 });
const A = {
  back: () => back(), close: closeModal, yes: () => { const f = modal.fn; closeModal(); f(); render(); }, tab: v => { tab = v; }, filter: v => { filter = v; }, graph: () => { showGraph = !showGraph; },
  lang: v => save({ ...data, chinese: v !== 'EN', simplified: v === 'HANS' }), look: v => save({ ...data, look: v }), currency: v => save({ ...data, currency: v }),
  backup: () => send(new Blob([JSON.stringify(data)], { type: 'application/json' }), 'sparrow-backup-' + c.localDay(Date.now()) + '.json', false), restore,
  install: async () => { const e = install; install = null; await e.prompt(); render(); },
  new: () => { const l = data.games[0], rules = rulesFor(l ? l.rules.set : 'HK'), opening = c.freshOpening(rules); go({ t: 'new', name: '', day: null, names: l ? [...l.players] : ['', '', '', ''], rules, late: false, opening, minus: freshMinus(opening) }); },
  set: v => { const s = top(); if (v === s.rules.set) return; s.rules = rulesFor(v, s.rules.currency); s.opening = c.freshOpening(s.rules); s.minus = freshMinus(s.opening); }, cur: v => { const s = top(); if (v !== s.rules.currency) s.rules = c.withStakesFor(s.rules, v); }, relabel: v => { const s = top(); s.rules = c.relabelled(s.rules, v); },
  fill: v => { const s = top(), i = s.names.findIndex(n => !n.trim()); if (i >= 0) s.names[i] = v; }, late: v => { top().late = v; },
  start: () => {
    const s = top(), g = { id: Date.now(), rules: s.rules, players: s.names.map((n, i) => n.trim() || t('Player ' + (i + 1), '玩家' + (i + 1), '玩家' + (i + 1))), hands: [], ended: false, opening: s.late && !c.sameOpening(s.opening, c.freshOpening(s.rules)) ? s.opening : null, name: s.name.trim(), day: s.day };
    save({ ...data, games: [g, ...data.games], lastRules: { ...data.lastRules, [g.rules.set]: g.rules }, currency: g.rules.currency }); stack.pop(); showGraph = false; go({ t: 'table', id: g.id });
  },
  stake: v => { const s = top(); s.rules = { ...s.rules, table: c.hkTable(v, stakeOf(s.rules)?.half ?? true) }; }, half: v => { const s = top(); s.rules = { ...s.rules, table: c.hkTable(stakeOf(s.rules)?.x ?? c.hkStakes(s.rules.currency)[0], v) }; }, amounts: () => { const s = top(); s.amounts = !s.amounts; },
  startRet: v => { const s = top(), [start, ret] = v.split(',').map(Number); s.rules = { ...s.rules, start, ret }; s.opening = c.freshOpening(s.rules); s.minus = freshMinus(s.opening); }, uma: v => { const s = top(), [umaLow, umaHigh] = v.split(',').map(Number); s.rules = { ...s.rules, umaLow, umaHigh }; },
  flip: i => { const s = top(); s.minus[i] = !s.minus[i]; setOpen(o => ({ scores: o.scores.map((v, j) => j === i ? (s.minus[i] ? -Math.abs(v) : Math.abs(v)) + 0 : v) })); }, adjust: i => { const s = top(), r = s.rules || game(s.id).rules, off = c.openingOff(s.opening, r); setOpen(o => ({ scores: o.scores.map((v, j) => j === i ? v - off : v) })); },
  oWind: v => setOpen(o => ({ turn: v * 4 + o.turn % 4 })), oDealer: v => setOpen(o => ({ turn: Math.floor(o.turn / 4) * 4 + v })), oStreak: v => setOpen(() => ({ streak: v })), oPot: v => setOpen(() => ({ pot: v * 1000 })),
  openGame: id => { showGraph = false; go({ t: 'table', id }); }, editGame: () => { const g = game(top().id); go({ t: 'edit', id: g.id, name: g.name, day: g.day, rules: g.rules }); }, openEdit: () => { const g = game(top().id), opening = g.opening || c.freshOpening(g.rules); go({ t: 'opening', id: g.id, opening, minus: freshMinus(opening) }); },
  saveOpening: () => { const s = top(); update(s.id, g => ({ ...g, opening: c.sameOpening(s.opening, c.freshOpening(g.rules)) ? null : s.opening })); back(); }, unify: () => update(top().id, g => recalc(g, g.rules)),
  saveEdit: () => { const s = top(), ch = editChanges(s, game(s.id)); update(s.id, g => { const n = ch.info ? { ...g, name: s.name.trim(), day: s.day } : g; return ch.rules ? recalc(n, s.rules) : n; }); back(); },
  win: i => record(c.newHand('WIN', { wins: [c.newWin(i)] }), null, false), hand: i => { const g = game(top().id); record(g.hands[i], i, true); },
  draw: () => { if (game(top().id).rules.set === 'RIICHI') record(c.newHand('DRAW'), null, true); else { put(c.newHand('DRAW')); toast(t('Draw recorded', '已記錄流局', '已记录流局')); } },
  penalty: () => { const r = game(top().id).rules; record(c.newHand('PENALTY', { penaltyEach: r.set === 'HK' ? c.hkSelfDrawShare(r, r.limitFaan) : r.set === 'TW' ? r.twBase + r.twTai * 5 : r.set === 'RIICHI' ? 4000 : 10 }), null, true); },
  undo: () => { const g = game(top().id), s = c.replay(g); ask(t('Undo the last hand?', '取消上一鋪？', '撤销上一把？'), t.describe(g, g.hands.at(-1), s.steps.at(-1).values), t('Undo', '取消此鋪', '撤销'), () => update(g.id, x => ({ ...x, hands: x.hands.slice(0, -1) }))); }, settle: () => go({ t: 'settle', id: top().id }),
  from: v => { const s = top(); s.decided = true; s.tab = 0; setHand(h => v === 'self' ? { wins: h.wins.slice(0, 1), discarder: null } : { wins: h.wins.filter(w => w.player !== v), discarder: v, liable: null }); },
  also: i => { const s = top(), on = s.hand.wins.some(w => w.player === i); s.tab = on ? 0 : s.hand.wins.length; setHand(h => ({ wins: on ? h.wins.filter(w => w.player !== i) : [...h.wins, c.newWin(i, { byPattern: h.wins[0].byPattern })] })); },
  liable: v => setHand(() => ({ liable: v })), whose: v => { top().tab = v; }, tenpai: i => setHand(h => ({ tenpai: flip(h.tenpai, i) })), abortive: v => setHand(() => ({ abortive: v, tenpai: [] })), offender: v => setHand(() => ({ offender: v })),
  stick: i => setHand(h => { const at = h.wins.findIndex(w => w.player === i && w.byPattern), on = h.riichi.includes(i); if (at < 0) return { riichi: flip(h.riichi, i) }; const p = { ...h.wins[at].picks }; if (on) { delete p['立直']; delete p['雙立直']; delete p['一發']; } else p['立直'] = 1; return { wins: h.wins.map((w, j) => j === at ? { ...w, picks: p, open: false } : w) }; }),
  mode: v => { const s = top(), r = s.hand.rules || game(s.id).rules, self = s.hand.discarder === null; setWin(w => { if (v) return { byPattern: true }; if (!w.byPattern) return {}; const e = c.evaluate(r, w, self); return { byPattern: false, yakuman: e.yakuman, fu: e.fu || w.fu, total: e.yakuman ? 13 : self && cash(r) ? Math.max(0, e.n - 1) : e.n }; }); },
  pattern: v => { const s = top(), set = (s.hand.rules || game(s.id).rules).set; setWin(w => ({ picks: c.toggle(set, w.picks, c.pattern(set, v)) })); },
  saveHand: () => { const s = top(); put(withSticks((s.hand.rules || game(s.id).rules).set, s.hand)); back(); }, askRemove: () => { const s = top(); ask(t('Delete this hand?', '刪除此鋪？', '删除这一把？'), t('Later hands will be worked out again without it.', '之後各鋪會重新計算。', '之后各把会重新计算。'), t('Delete', '刪除', '删除'), () => { update(s.id, g => ({ ...g, hands: g.hands.filter((_, i) => i !== s.index) })); back(); }); },
  finish: () => { update(top().id, g => ({ ...g, ended: true })); home(); }, reopen: () => update(top().id, g => ({ ...g, ended: false })), reopenBack: () => { update(top().id, g => ({ ...g, ended: false })); back(); },
  askDelete: () => { const g = game(top().id); ask(t('Delete this game?', '刪除此牌局？', '删除此牌局？'), t(`All ${g.hands.length} hands will be removed. This can\u2019t be undone.`, `全部${g.hands.length}鋪紀錄會被刪除，無法還原。`, `全部${g.hands.length}把记录都会被删除，且无法恢复。`), t('Delete game', '刪除牌局', '删除牌局'), () => { home(); save({ ...data, games: data.games.filter(x => x.id !== g.id) }); }); },
  share: () => sending(false), export: () => sending(true), pRounds: v => { parts.rounds = v; }, pGraph: v => { parts.graph = v; }, pPdf: v => { pdf = v; }, send: v => { doSend(v); },
};
const I = { // typing
  name: (v, i) => { top().names[i] = v; }, gname: v => { top().name = v; }, gday: v => { const s = top(), start = c.localDay(s.id ?? Date.now()); s.day = v && v !== start ? v : null; },
  faan: (v, i) => { const s = top(); s.rules = { ...s.rules, table: s.rules.table.map((x, j) => j === i ? v : x) }; }, score: (v, i) => { const s = top(); setOpen(o => ({ scores: o.scores.map((x, j) => j === i ? (s.minus[i] ? -v : v) + 0 : x) })); },
  penaltyEach: v => setHand(() => ({ penaltyEach: v })), 'w.total': v => setWin(() => ({ total: Math.min(v, 400) })),
};
function run(name, v) { if (A[name]) A[name](v); else if (name.startsWith('r.')) { const s = top(); s.rules = { ...s.rules, [name.slice(2)]: v }; } else if (name.startsWith('w.')) setWin(() => ({ [name.slice(2)]: v })); }
const parse = s => { try { return JSON.parse(s); } catch (e) { return s; } };
document.addEventListener('click', e => { const b = e.target.closest('[data-a]'); if (!b || b.disabled) return; const raw = b.dataset.v, name = b.dataset.a; run(name, raw === undefined ? undefined : name === 'fill' ? raw : parse(raw)); if (modal && dlg.open) showModal(); else render(); });
document.addEventListener('input', e => {
  const el = e.target, name = el.dataset.i; if (!name) return; let v = el.value;
  if (el.dataset.num) { const n = readNum(v, el.dataset.num === 'decimal'); if (n === null) { el.value = el.last ?? ''; return; } v = n; } el.last = el.value;
  const i = el.dataset.v === undefined ? undefined : +el.dataset.v; if (I[name]) I[name](v, i); else run(name, v); render();
});
document.addEventListener('focusout', e => { if (e.target.dataset?.i) setTimeout(render); }); // tidies a number once you leave it
document.addEventListener('keydown', e => {
  if (e.key === 'Enter' && e.target.matches?.('input[data-i]')) e.target.blur(); else if (e.key === 'Escape' && !dlg.open && stack.length > 1) back();
  const g = e.target.closest?.('[role=radiogroup]'); if (g && /^Arrow/.test(e.key)) { const l = [...g.querySelectorAll('[role=radio]:not(:disabled)')], n = l[(l.indexOf(e.target) + (/Right|Down/.test(e.key) ? 1 : -1) + l.length) % l.length]; e.preventDefault(); n?.focus(); }
});
function look2(e) { const el = e.target; if (!el.matches?.('canvas.graph')) return; const id = el.dataset.g, f = graphs[id]?.at; if (!f) return; const i = f(e.clientX - el.getBoundingClientRect().left); if (e.type === 'pointerdown') { el.moved = false; el.was = picks[id]; } else if (!(e.buttons || e.pointerType === 'mouse')) return; else if (picks[id] !== i) el.moved = true; if (picks[id] !== i) { picks[id] = i; render(); } }
document.addEventListener('pointerdown', look2); document.addEventListener('pointermove', look2);
document.addEventListener('pointerout', e => { if (e.pointerType === 'mouse' && e.target.matches?.('canvas.graph')) { delete picks[e.target.dataset.g]; render(); } });
matchMedia('(prefers-color-scheme: dark)').addEventListener('change', render);
addEventListener('beforeinstallprompt', e => { e.preventDefault(); install = e; render(); }); addEventListener('appinstalled', () => { install = null; render(); });
history.replaceState(null, ''); render(); D.fontReady().then(refresh);

if ('serviceWorker' in navigator && location.protocol === 'https:' || location.hostname === 'localhost') navigator.serviceWorker?.register('sw.js').then(r => {
  const ready = w => toast(t('A new version is ready.', '新版本已準備好。', '新版本已准备好。'), 0, t('Update', '更新', '更新'), () => w.postMessage('update'));
  if (r.waiting && navigator.serviceWorker.controller) ready(r.waiting);
  r.addEventListener('updatefound', () => { const w = r.installing; w.addEventListener('statechange', () => { if (w.state === 'installed' && navigator.serviceWorker.controller) ready(w); }); });
  const had = !!navigator.serviceWorker.controller; let once = false; navigator.serviceWorker.addEventListener('controllerchange', () => { if (had && !once) { once = true; location.reload(); } });
}).catch(e => console.warn('offline copy:', e));
