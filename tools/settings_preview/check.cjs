// node tools/settings_preview/check.cjs /tmp/Natro-Settings.html
const {pathToFileURL}=require('node:url');
const file=pathToFileURL(process.argv[2]).href;
const {chromium}=require('playwright'),assert=require('node:assert/strict');
(async()=>{const browser=await chromium.launch({executablePath:process.env.CHROMIUM_PATH||undefined})
try{for(const [key,width,height] of [['wide',1760,656],['mobile',390,844]]){
const p=await browser.newPage({viewport:{width,height},hasTouch:key==='mobile'}),mobile=key==='mobile';
p.setDefaultTimeout(5000);
p.on('pageerror',e=>{console.error('ERROR',e);process.exitCode=1});
p.on('request',r=>{if(!r.url().startsWith("file:"))throw Error(r.url())});
const shot=name=>process.env.SHOTS?p.screenshot({path:process.env.SHOTS+'/'+key+name+'.png'}):undefined,click=s=>p.locator(s).first().click(),check=async s=>assert(await p.locator(s).count(),s);
await p.goto(file);await shot('');await check('[data-group=hud]');
await click('[data-group=hud]');await click('[data-page=panel_hud]');await click('[data-tab="1"]');await shot('hud');
await click('.controls button[data-step="1"]');await check('text=61%');await click('#back');await click('#modal [data-act=keep]');await click('[data-page=panel_hud]');await click('[data-tab="1"]');await check('text=61%');await click('.controls button[data-step="1"]');
await check('text=62%');await click('#stage [data-act=discard]');
await click('[data-page=panel_hud]');await click('[data-tab="1"]');await check('text=61%');await click('#stage [data-act=discard]');
await p.fill('#query','HUD между строками');await shot('search');await click('[data-result]');await check('.hit');await click('#notes');await p.fill('#note','Тест интерфейса');await click('[data-act=all]');assert((await p.inputValue('#list')).includes('Тест интерфейса'));await click('[data-act=dismiss]');await click('#back');assert.equal(await p.inputValue('#query'),'HUD между строками');await click('#clear');
if(mobile)await click('#back');
await click('#type');await click('#type');await click('#type');await click('#theme');await click('[data-group=phone]');await shot('phone');await click('[data-page=connector_phone]');await click('[data-tab="2"]');await shot('charge');
let stat=await p.evaluate(()=>{
const errors=[];let tabs=0;
function inspect(k){const overflow=[...document.querySelectorAll('.row,header,footer,.shell,.group,main,.scroll,.work,nav')].filter(el=>el.scrollWidth>el.clientWidth+2);if(overflow.length)errors.push([k,overflow[0].className,overflow[0].scrollWidth,overflow[0].clientWidth])}
leave(false);
for(const [id] of menu.groups){g=id;depth=true;render();inspect(id)}
for(const o of menu.pages){openPage(o);for(const t of Object.keys(o.sections)){tabTo(t);tabs++;inspect(o.id+' '+t)}leave(false)}
return {tabs,errors}
});console.log(key,stat);assert.deepEqual(stat.errors,[]);
await p.close()
}}finally{await browser.close()}})().catch(e=>{console.error(e);process.exit(1)})
