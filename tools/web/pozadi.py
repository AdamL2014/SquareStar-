"""pozadí šatníku: vyfotí tools/web/bg/bg.html do web/src/img/bg-*.webp; před spuštěním zkopíruj bg.html do web/src (http server na 8131) a potom ho zase smaž"""
from playwright.sync_api import sync_playwright
from PIL import Image
with sync_playwright() as p:
    b=p.chromium.launch(args=['--use-gl=swiftshader','--enable-webgl','--ignore-gpu-blocklist'])
    for k in('satna','mars','louka'):
        c=b.new_page(viewport={'width':900,'height':1040}); c.on('pageerror',lambda e:print('ERR',str(e)[:200])); c.goto('http://localhost:8131/bg.html#'+k); c.wait_for_function("document.title=='ok'",timeout=20000); c.wait_for_timeout(200); c.screenshot(path=f'/tmp/bg-{k}.png'); Image.open(f'/tmp/bg-{k}.png').convert('RGB').save(f'/home/claude/squarestar-/web/src/img/bg-{k}.webp',quality=80,method=6)
    b.close()
