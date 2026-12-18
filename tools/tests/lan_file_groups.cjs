/* SPDX-License-Identifier: GPL-3.0-or-later */
// Run the production LAN client on a minimal DOM double. No browser/vehicle required.
'use strict';
const assert = require('node:assert/strict');
const {readFileSync} = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const assets = path.join(__dirname, '../../app/src/main/assets/lan');
const html = readFileSync(path.join(assets, 'index.html'), 'utf8');
class Element {
  constructor() { this.children=[]; this.textContent=''; }
  addEventListener(name, handler) { this[name]=handler; }
  replaceChildren(...rows) { this.children=rows; }
  append(...rows) { this.children.push(...rows); }
  closest() { return this.group; }
  querySelector(tag) { assert.equal(tag,'p'); return this.empty; }
  remove() {}
}
const ids = new Map();
for (const [,id] of html.matchAll(/\bid="([^"]+)"/g)) {
  assert(!ids.has(id),id);
  ids.set(id,new Element());
}
const get = id => { assert(ids.has(id), id); return ids.get(id); };
const groups = [...html.matchAll(/<details\b([^>]*)>([\s\S]*?)<\/details>/g)];
assert.equal(groups.length,2);
for (const [,attrs,body] of groups) {
  assert.doesNotMatch(attrs,/\b(open|name)\b/); // Closed, independently expandable.
  assert.doesNotMatch(body,/<button|<input|<progress/);
  const [,listId] = body.match(/<ul id="([^"]+)"/);
  assert(body.match(/<summary>[\s\S]*?<\/summary>/)[0].includes('id="'+listId+'Count"'));
  assert(body.includes('<p class="hint" hidden>'));
  get(listId).group = Object.assign(new Element(),{open:false,empty:{hidden:true}});
}

const files = n => Array.from({length:n},(_,i)=>({id:'id-'+i,name:'Копия '+i+'.ipa',size:1234}));
const routes = {'/api/status':{},'/api/files':{files:files(100)},'/api/natro-files':{files:files(1000)}};
routes['/api/files'].files[0].name='<a>скачать</a>.apk';
routes['/api/natro-files'].files[1].size=256*1024*1024+1;
routes['/api/natro-files'].files[2].name='Копия 0.ipa';
let downloaded;
const document = {
  getElementById:get,addEventListener(){},body:new Element(),
  createElement(tag) {
    const node=new Element();
    if(tag==='a') node.click=()=>{downloaded=node.download;};
    return node;
  }
};
const storage={getItem:key=>key==='natroToken'?'TEST':null,removeItem(){}};
const env = {
  document,localStorage:storage,sessionStorage:storage,location:{host:'fixture'},
  setInterval(){},setTimeout(){},URL:{createObjectURL:()=>'blob:fixture'},
  async fetch(url, options) {
    assert.equal(options.headers.Authorization,'Bearer TEST');
    if(url==='/api/natro-file/id-2') return {ok:true,blob:async()=>({size:1234}),headers:{get:()=>1234}};
    assert(Object.hasOwn(routes,url),url);
    const data=await routes[url];
    return {ok:!data.error,status:data.status || 200,json:async()=>data};
  }
};
vm.runInNewContext(readFileSync(path.join(assets,'client.js'),'utf8'),env);
const toggle = group => { group.open=!group.open; group.toggle(); };
async function replay() {
  await new Promise(resolve=>setImmediate(resolve));
  const a=get('fileList'),b=get('natroFileList');
  const countA=get('fileListCount'),countB=get('natroFileListCount');
  assert.equal(countA.textContent,'100'); assert.equal(countB.textContent,'1000');
  assert.equal(a.children.length+b.children.length,0);
  toggle(a.group);
  assert.equal(a.children.length,100); assert.equal(b.children.length,0);
  assert.equal(a.children[0].children[0].textContent,'<a>скачать</a>.apk');
  toggle(b.group);
  assert(a.group.open && b.group.open);
  assert.equal(b.children.length,1000);
  assert(b.children[1].children[1].disabled);
  await b.children[2].children[1].onclick();
  assert.equal(downloaded,'Копия 0.ipa'); // Same name as row 0, distinct ID.
  toggle(a.group);
  routes['/api/files']={files:files(2)};
  routes['/api/natro-files']={files:files(1)};
  await env.files(); // Same refresh as after uploading.
  assert(!a.group.open && b.group.open);
  assert.equal(a.children.length,0); assert.equal(b.children.length,1);
  assert.equal(countA.textContent,'2');assert.equal(countB.textContent,'1');
  toggle(a.group); assert.equal(a.children.length,2);
  routes['/api/files']={files:[]};
  await get('refreshFiles').click();
  assert(a.group.open && !a.group.empty.hidden && b.group.open);
  assert.equal(a.children.length,0);assert.equal(countA.textContent,'0');
  routes['/api/natro-files']={error:'Нет доступа',status:403};
  await get('refreshNatroFiles').click();
  assert.equal(get('natroFolderState').textContent,'Нет доступа');
  assert.equal(b.children.length,0); assert.equal(countB.textContent,'—');
  assert(b.group.empty.hidden && b.group.open);
  let release;
  routes['/api/natro-files']=new Promise(resolve=>{release=resolve;});
  const delayed=get('refreshNatroFiles').click();
  routes['/api/natro-files']={files:[]};
  await env.files();
  release({files:files(5)}); await delayed;
  assert.equal(countB.textContent,'0');assert(!b.group.empty.hidden);
  routes['/api/files']={error:'Сеанс завершён',status:401};
  await get('refreshFiles').click();
  assert(!a.group.open && !b.group.open && get('workspace').hidden);
  assert.equal(countA.textContent,'—');assert.equal(countB.textContent,'—');
  console.log('PASS: two independent file groups, 100 + 1000 files');
}
replay().catch(error=>{console.error(error);process.exitCode=1;});
