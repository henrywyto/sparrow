// Checks the web app's scoring against results worked out by the Android app.
// First run ./gradlew testDebugUnitTest, which writes fixtures.json, then: node web/test/parity.mjs
import fs from 'node:fs';
import assert from 'node:assert/strict';
import * as c from '../core.js';
const here = new URL('.', import.meta.url), f = JSON.parse(fs.readFileSync(new URL('fixtures.json', here)));
let hands = 0;
f.games.forEach((x, i) => {
  const g = c.readBackup(JSON.stringify({ games: [x.game] })).games[0], s = c.replay(g), net = c.payouts(g.rules, s), at = 'game ' + i + ' ' + g.rules.set;
  assert.deepEqual(JSON.parse(JSON.stringify(g)), x.game, at + ' reads back unchanged');
  s.steps.forEach((st, n) => { hands++;
    assert.deepEqual([st.wind, st.dealer, st.streak], x.steps[n].at, at + ' hand ' + n); assert.deepEqual(st.deltas.map(v => v + 0), x.steps[n].deltas, at + ' hand ' + n);
    assert.deepEqual(st.values.map(v => [v.n, v.fu, v.yakuman, v.problem]), x.steps[n].values, at + ' hand ' + n); });
  assert.deepEqual(s.scores, x.scores, at); assert.deepEqual([s.turn, s.streak, s.pot], x.end, at); assert.deepEqual(net.map(v => v + 0), x.net, at);
  assert.deepEqual(c.settle(net).map(p => [p.from, p.to, p.amount]), x.pays, at); assert.equal(c.openingOff(g.opening || c.freshOpening(g.rules), g.rules), x.off);
  assert.deepEqual(c.trackGame(g, () => '').lines, x.track, at);
});
const games = f.games.map(x => x.game);
assert.deepEqual(c.stats(games).map(o => ({ name: o.name, n: [o.games, o.hands, o.wins, o.selfDraws, o.dealIns], net: o.net, best: o.best })), f.stats);
for (const code of c.CURRENCIES.map(x => x.code)) { const t = c.trackGames(games, games, code, () => ''); assert.deepEqual({ names: t.names, lines: t.lines }, f['across' + code]); }
assert.deepEqual([5, 10, 25, 50, 100].flatMap(x => [c.hkTable(x, true), c.hkTable(x, false)]), f.tables);
assert.deepEqual([0, 5, -5, 100, 123450, -98765432, 10].flatMap(x => [c.money(x), c.money(x, 'GBP', true, true), c.money(x, 'JPY'), c.money(x, 'TWD', true, true), c.points(x, true)]), f.money);
assert.deepEqual([[0, 0], [-8000, 9000], [0, 37], [-123456, 5], [-1, 1]].map(x => c.ticks(...x)), f.ticks);
for (const s of c.SETS) for (const code of c.CURRENCIES.map(x => x.code)) assert.deepEqual(c.defaultRules(s, code), f.defaults[s + code]);
const b = c.readBackup(JSON.stringify(f.backup)); assert.deepEqual(JSON.parse(JSON.stringify(b)), f.backup);
assert.equal(c.merge(c.emptyData(), b).games.length, 6);
for (const bad of ['', '[]', '{}', '{"games":[{"id":1,"rules":{},"players":["A"]}]}', '{"games":[{"id":"<b>","rules":{},"players":["A","B","C","D"]}]}', '{"games":[{"id":1,"rules":{"set":"HK","limitFaan":99},"players":["A","B","C","D"]}]}']) assert.throws(() => c.readBackup(bad), undefined, bad);
for (const [tag, l] of Object.entries({ 'zh': 'HANS', 'zh-CN': 'HANS', 'zh-Hans-HK': 'HANS', 'zh-HK': 'HANT', 'zh-TW': 'HANT', 'zh-Hant-CN': 'HANT', 'en-GB': 'EN', 'ja': 'EN' })) assert.equal(c.langOf(tag), l, tag);
// For the Android tests to read in turn
fs.writeFileSync(new URL('web-backup.json', here), JSON.stringify(c.merge(c.emptyData(), b)));
console.log(`Same results as Android: ${f.games.length} games, ${hands} hands`);
