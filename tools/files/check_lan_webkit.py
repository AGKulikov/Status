# SPDX-License-Identifier: GPL-3.0-or-later
"""Mobile integration check using production LAN resources and an isolated mock server.
Run from the project root after installing Python Playwright and its WebKit browser.
"""
from playwright.sync_api import sync_playwright,expect
from pathlib import Path
from urllib.parse import urlparse
assets = Path("app/src/main/assets/lan")
def mock(route):
    path=urlparse(route.request.url).path
    if path in ['/','/client.css','/client.js']:
        route.fulfill(path=str(assets / (path[1:] or 'index.html')))
    elif path=='/api/status':
        route.fulfill(json={'adb':'нет','commandsAllowed':False})
    elif path in ['/api/files','/api/natro-files']:
        n=100 if path=='/api/files' else 1000
        route.fulfill(json={'files':[{'name':('Фото' * 28 if i==0 else 'Копия') + str(i)+'.ipa','id':str(i),'size':5000} for i in range(n)]})
    else: route.abort()
with sync_playwright() as p:
    browser=p.webkit.launch(headless=True)
    for width in [320,390,430]:
        ctx=browser.new_context(viewport={'width':width,'height':812},has_touch=True,is_mobile=True,locale='ru-RU')
        page=ctx.new_page()
        page.set_default_timeout(12000)
        page.route('**/*', mock)
        page.add_init_script("sessionStorage.setItem('natroToken','sample')")
        errors=[]
        page.on('pageerror',lambda error: errors.append(error))
        page.goto('http://natro.test/')
        expect(page.locator('#natroFileListCount')).to_have_text('1000')
        expect(page.locator('#fileListCount')).to_have_text('100')
        expect(page.locator('details[open],details li')).to_have_count(0)
        boxes=page.locator("details summary")
        for i, count in enumerate([100,1000]):
            boxes.nth(i).tap()
            expect(page.locator('details').nth(i).locator('li')).to_have_count(count)
            expect(page.locator("details[open]")).to_have_count(i+1)
            size=page.locator("details").nth(i).locator('ul').evaluate('(u)=>[u.clientHeight,u.scrollHeight,u.clientWidth,u.scrollWidth,document.documentElement.scrollWidth,window.innerWidth]')
            print(width,i,size)
            assert 0 < size[0] < size[1] and size[0]<=400 and size[2]>=size[3] and size[4]==size[5]
        boxes.nth(0).tap()
        page.locator('#refreshNatroFiles').tap()
        expect(page.locator('#refreshNatroFiles')).to_be_enabled()
        expect(page.locator('#natroFileList li')).to_have_count(1000)
        expect(page.locator('#fileList')).to_be_hidden()
        expect(page.locator('#natroFileList')).to_be_visible()
        boxes.nth(1).tap()
        expect(page.locator('details[open]')).to_have_count(0)
        assert not errors,errors
        ctx.close()
    browser.close()
    print('PASS mobile touch, two independent groups, long names, bounded height, 100 + 1000')
