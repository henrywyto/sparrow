"""Plays through the web app in WebKit (Safari's engine) and Chromium and saves pictures. Needs: pip install playwright pypdf; playwright install webkit
Run: python3 web/test/play.py [folder for pictures]"""
import functools, http.server, json, os, sys, tempfile, threading
from playwright.sync_api import sync_playwright, expect
WEB = os.path.dirname(os.path.dirname(os.path.abspath(__file__))); OUT = sys.argv[1] if len(sys.argv) > 1 else tempfile.mkdtemp(); os.makedirs(OUT, exist_ok=True)
class H(http.server.SimpleHTTPRequestHandler):
    extensions_map = {**http.server.SimpleHTTPRequestHandler.extensions_map, '.js': 'text/javascript', '.woff2': 'font/woff2', '.webmanifest': 'application/manifest+json'}
    def log_message(self, *a): pass
srv = http.server.ThreadingHTTPServer(('localhost', 0), functools.partial(H, directory=WEB)); threading.Thread(target=srv.serve_forever, daemon=True).start()
URL = f'http://localhost:{srv.server_port}/'
SEED = '''async()=>{const c=await import('./core.js');const d=c.emptyData();let seed=7;const R=n=>(seed=(seed*16807)%2147483647)%n;
const names=['Amy','Ben','Chloe','阿明'];['MCR','TW','RIICHI','HK'].forEach((set,k)=>{const g={id:1798000000000+k*864e5,rules:c.defaultRules(set),players:k===1?['Amy','Ben','Uncle Wong','阿明']:names,hands:[],ended:k===0,opening:null,name:k===3?'Boxing Day':'',day:null};
for(let i=0;i<14;i++){const w=R(4),self=R(3)===0;g.hands.push(c.newHand('WIN',{wins:[c.newWin(w,{byPattern:false,total:set==='MCR'?8+R(20):3+R(5)})],discarder:self?null:(w+1+R(3))%4}))}
g.hands.push(c.newHand('DRAW'));d.games.unshift(g)});d.chinese=false;d.look='LIGHT';localStorage.setItem('sparrow',JSON.stringify(d))}'''
def go(pw, name, size, touch):
    b = pw.webkit.launch() if name == 'webkit' else pw.chromium.launch(channel='chrome', args=['--enable-unsafe-swiftshader'])
    x = b.new_context(viewport=size, device_scale_factor=2, has_touch=touch, locale='en-GB', accept_downloads=True); p = x.new_page(); errs = []
    p.on('pageerror', lambda e: errs.append(str(e))); p.on('console', lambda m: errs.append(m.text) if m.type == 'error' else None)
    tag = f'{name}-{size["width"]}'; shot = lambda n: (p.wait_for_timeout(250), p.screenshot(path=f'{OUT}/{tag}-{n}.png'))
    tap = lambda s, exact=True: p.get_by_role('button', name=s, exact=exact).or_(p.get_by_role('radio', name=s, exact=exact)).or_(p.get_by_role('switch', name=s, exact=exact)).or_(p.get_by_role('checkbox', name=s, exact=exact)).first.click()
    scores = lambda: p.evaluate("async()=>{const c=await import('./core.js');return c.replay(JSON.parse(localStorage.sparrow).games[0]).scores}")
    p.goto(URL); expect(p.get_by_text('Four players, one table')).to_be_visible(); shot('empty')
    # A Hong Kong game: 7 faan ticked, self-draw makes 8, and HK$128 is split between three
    tap('Start a game')
    for i, n in enumerate(['Amy', 'Ben', '<b>Chloe', '阿明']): p.locator(f'#name{i}').fill(n)
    shot('new'); tap('Start game'); p.get_by_title('Record a win').filter(has_text='Amy').click(); expect(p.get_by_role('button', name='Save hand')).to_be_disabled()
    tap('Self-draw')
    for n in ['All chows', 'All pungs', 'Mixed one suit', 'Dragon pung']: tap(n)
    expect(p.get_by_role('button', name='All chows')).to_be_disabled(); shot('record'); tap('Save hand'); assert scores() == [12810, -4270, -4270, -4270], scores()
    p.get_by_title('Record a win').filter(has_text='Ben').click(); tap('<b>Chloe discarded'); tap('Type the total'); tap('4'); tap('Save hand'); assert scores() == [12810, -1070, -7470, -4270], scores()
    assert p.locator('#app b b').count() == 0 # names are shown as typed, never as HTML
    tap('Draw'); tap('Undo'); p.locator('dialog').get_by_role('button', name='Undo').click(); assert p.evaluate('JSON.parse(localStorage.sparrow).games[0].hands.length') == 2
    # Edit the stakes: every hand follows. Then edit and delete a hand
    tap('Edit game'); tap('Edit amounts'); f = p.locator('#faan4'); f.click(); f.fill(''); p.keyboard.type('40.5'); assert p.evaluate('document.activeElement.id') == 'faan4'; tap('Save changes'); assert scores()[1] == 4050 - 4270, scores()
    p.locator('.row-card').first.click(); tap('Delete'); p.locator('dialog').get_by_role('button', name='Delete').click(); assert scores() == [12810, -4270, -4270, -4270]
    # Join late
    p.get_by_text('Joined late?').click(); p.locator('#score0').fill('120'); p.locator('#score1').fill('50.5'); p.get_by_label('Ben is winning. Switch to losing').click(); expect(p.get_by_role('button', name='Save', exact=True)).to_be_disabled(); shot('late'); tap('Adjust 阿明'); tap('South'); tap('Save')
    assert scores() == [24810, -9320, -4270, -11220], scores()
    # The browser's Back button moves one screen at a time
    tap('Settle'); expect(p.locator('h1')).to_have_text('Settle up'); p.go_back(); expect(p.locator('h1')).to_have_text('Hong Kong'); p.go_back(); expect(p.locator('h1')).to_have_text('Sparrow')
    # Every look and language
    p.evaluate(SEED); p.reload()
    for look in ['LIGHT', 'DARK', 'GLASS']:
        for code, zh, cn in [("en", False, False), ("zh", True, False), ("cn", True, True)]:
            p.evaluate('([l,z,s])=>{const d=JSON.parse(localStorage.sparrow);d.look=l;d.chinese=z;d.simplified=s;localStorage.sparrow=JSON.stringify(d)}', [look, zh, cn]); p.reload(); k = f'{code}-{look.lower()}'
            p.wait_for_timeout(500); shot(k + '-games'); p.locator('.row-card').first.click(); shot(k + '-table'); p.locator('.row-card').nth(2).click(); shot(k + '-record'); p.locator('.back').click(); p.locator('[data-a=settle]').click(); p.wait_for_timeout(200); p.evaluate('scrollTo(0,500)'); shot(k + '-settle')
            p.locator('.back').click(); p.locator('.back').click(); p.locator('.tab').nth(1).click(); shot(k + '-players'); p.locator('.tab').nth(2).click(); shot(k + '-settings')
            if cn: assert 'undefined' not in p.locator('body').inner_text(); expect(p.locator('h1')).to_have_text('设置')
            assert p.evaluate('document.documentElement.scrollWidth<=innerWidth'), 'sideways scrolling'
    p.evaluate("()=>{const d=JSON.parse(localStorage.sparrow);d.chinese=false;localStorage.sparrow=JSON.stringify(d)}"); p.reload()
    # Backup, wipe, restore
    p.locator('.tab').nth(2).click(); p.wait_for_timeout(200)
    with p.expect_download() as d: tap('Save backup')
    path = f'{OUT}/{tag}-backup.json'; d.value.save_as(path); before = p.evaluate('JSON.parse(localStorage.sparrow).games'); p.evaluate("localStorage.removeItem('sparrow')"); p.reload(); p.locator('.tab').nth(2).click()
    with p.expect_file_chooser() as fc: tap('Restore')
    fc.value.set_files(path); expect(p.locator('#toast')).to_contain_text('4'); assert p.evaluate('JSON.parse(localStorage.sparrow).games') == before
    with p.expect_file_chooser() as fc: tap('Restore')
    fc.value.set_files(WEB + '/icon.svg'); expect(p.locator('#toast')).to_contain_text('isn')
    # Export
    p.locator('.tab').nth(0).click(); p.locator('.row-card').first.click(); p.locator('[data-a=settle]').click(); tap('Export'); shot('export')
    with p.expect_download() as d: p.locator('dialog').get_by_role('button', name='Export').click()
    assert d.value.suggested_filename.startswith('Boxing Day') and d.value.suggested_filename.endswith('.pdf'), d.value.suggested_filename; d.value.save_as(f'{OUT}/{tag}.pdf')
    tap('Export'); p.locator('dialog').get_by_role('radio', name='Picture').click(); tap('Result graph')
    with p.expect_download() as d: p.locator('dialog').get_by_role('button', name='Export').click()
    d.value.save_as(f'{OUT}/{tag}-export.png'); g = p.locator('canvas.graph'); g.scroll_into_view_if_needed(); bb = g.bounding_box(); p.mouse.click(bb['x'] + bb['width'] * .4, bb['y'] + 80); expect(p.get_by_text('After hand', exact=False)).to_be_visible()
    print(tag, 'passed;', 'errors:' if errs else 'no errors', errs[:4]); bad = bool(errs); b.close(); return bad
with sync_playwright() as pw:
    bad = [go(pw, 'webkit', {'width': 390, 'height': 780}, True), go(pw, 'chromium', {'width': 1280, 'height': 800}, False)]
    # Offline, through the service worker
    b = pw.chromium.launch(channel='chrome'); x = b.new_context(); p = x.new_page(); p.goto(URL); p.evaluate('navigator.serviceWorker.ready.then(()=>1)'); p.wait_for_timeout(500); p.reload(); x.set_offline(True); srv.shutdown(); p.reload(); expect(p.locator('h1')).to_be_visible(); print('offline passed'); b.close()
sys.exit(any(bad))
