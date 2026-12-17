"use strict";
// Local files only. Use --chromium for Playwright; default runs the same page
// script in Node 24 with DOM stand-ins and real file-backed Blob.slice reads.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const vm = require("node:vm");
const {execFileSync} = require("node:child_process");
const tmp = fs.mkdtempSync(path.join(require("node:os").tmpdir(), "natro-xl-"));
const MiB = 1024 * 1024, block = MiB / 2;
const now = Date.parse("2026-12-17T07:30:00Z");
class Clock extends Date { static now() { return now; } }
const AsyncFunction = Object.getPrototypeOf(async function () {}).constructor;
const leak = /PRIVATE_FIXTURE|ABCDE12345|589D313C|encodedProfile|resultCode/;

function fixture() {
  const cli = (args, input) => execFileSync("openssl", args, {cwd: tmp, input, stdio:"pipe"});
  cli(["req", "-x509", "-newkey", "ec", "-pkeyopt", "ec_paramgen_curve:P-256", "-nodes",
    "-days", "2", "-subj", "/CN=Offline test", "-keyout", "key", "-out", "cert"]);
  return cli(["cms", "-sign", "-binary", "-nodetach", "-outform", "DER",
    "-signer", "cert", "-inkey", "key"], `<?xml version="1.0"?><plist version="1.0"><dict>
<key>UUID</key><string>589D313C-2222-431A-9933-ABCD1234FED1</string>
<key>CreationDate</key><date>2026-12-17T07:29:00Z</date>
<key>ExpirationDate</key><date>2026-12-24T07:29:00Z</date>
<key>TeamIdentifier</key><array><string>ABCDE12345</string></array>
<key>ApplicationIdentifierPrefix</key><array><string>ABCDE12345</string></array>
<key>Platform</key><array><string>iOS</string></array>
<key>Entitlements</key><dict>
<key>application-identifier</key><string>ABCDE12345.ru.natro.installtest.ABCDE12345</string>
<key>com.apple.developer.team-identifier</key><string>ABCDE12345</string>
<key>get-task-allow</key><true/>
</dict></dict></plist>`);
}

async function inChromium(browser, html, file, stats) {
  const page = await browser.newPage({viewport:{width:390,height:710}});
  page.on("pageerror", e => stats.error = e);
  await page.route("**/*", route => { stats.network++; return route.abort(); });
  await page.setContent(html);
  await page.evaluate(time => {
    Date.now = () => time;
    const slice = Blob.prototype.slice;
    window.stats = {max:0, total:0};
    Blob.prototype.slice = function (...args) {
      const piece = slice.apply(this, args);
      window.stats.max = Math.max(window.stats.max, piece.size);
      window.stats.total += piece.size;
      return piece;
    };
  }, now);
  await page.locator("input[type=file]").setInputFiles(file);
  await page.waitForFunction(() => ["done","error"].includes(document.body.dataset.state),
    undefined, {timeout:60000});
  Object.assign(stats, await page.evaluate(() => ({...window.stats,
    text:document.body.innerText, state:document.body.dataset.state})));
  return {eval: expr => page.evaluate(expr), close: () => page.close()};
}

async function inNode(html, file, stats) {
  const blob = await fs.openAsBlob(file);
  const inputFile = {name:path.basename(file), size:blob.size, slice(...args) {
    const piece = blob.slice(...args);
    stats.max = Math.max(stats.max, piece.size);
    stats.total += piece.size;
    return piece;
  }};
  const element = () => ({style:{}, dataset:{}, addEventListener(type, handler) { this["on"+type] = handler; }});
  const elements = {input:element()};
  for (const [, id] of html.matchAll(/\bid=["']([\w-]+)["']/g)) {
    elements[id] = element();
  }
  const document = {body:{dataset:{}}, getElementById:id => elements[id],
    querySelector:s => elements[s.replace(/^#/, "")]};
  const ctx = vm.createContext({document, Date:Clock, atob, btoa, TextDecoder,
    setTimeout, clearTimeout, performance, requestAnimationFrame: fn => setImmediate(fn),
    fetch() { stats.network++; throw Error("unexpected network"); }});
  ctx.window = ctx;
  for (const [,js] of html.matchAll(/<script[^>]*>([\s\S]*?)<\/script>/gi)) vm.runInContext(js,ctx);
  const input = Object.values(elements).find(e => e.onchange);
  input.files = [inputFile];
  await input.onchange({target:input});
  stats.state = document.body.dataset.state;
  stats.text = Object.values(elements).map(e => e.textContent).join(" ");
  return {eval:expr => vm.runInContext(expr,ctx), close() {}};
}

async function main() {
  execFileSync(process.execPath,[path.join(__dirname,"package.cjs"),tmp,"--xl"]);
  const {script} = JSON.parse(fs.readFileSync(path.join(tmp,"Natro-Profile-XL.scriptable"),"utf8"));
  const run = new AsyncFunction("WebView","Alert","DocumentPicker","Data","Script","Date","console",script);
  const cms = fixture();
  const record = "[SideSign] sendRequest response: " + JSON.stringify({
    resultCode:0, provisioningProfile:{encodedProfile:cms.toString("base64")}
  }, null, 2) + "\n";
  const browser = process.argv.includes("--chromium") ? await require("playwright").chromium.launch({
    executablePath:process.env.CHROMIUM_PATH
  }) : null;
  let cases = 0;
  async function test(label, size, writes, expected, cancel = false) {
    const file = path.join(tmp,"console_" + (++cases) + ".log");
    const fd = fs.openSync(file,"wx");
    try {
      fs.ftruncateSync(fd,size);
      for (const [pos, chunk] of writes) fs.writeSync(fd,chunk,pos);
    } finally { fs.closeSync(fd); }
    const saved = [], prompts = [], stats = {network:0,max:0,total:0};
    let view;
    class WebView {
      async loadHTML(html) { this.html = html; }
      async present() {
        try {
          view = await (browser ? inChromium(browser,this.html,file,stats) : inNode(this.html,file,stats));
        } catch(e) { stats.error = e; throw e; }
      }
      async evaluateJavaScript(expr) {
        const result = await view.eval(expr);
        stats.consumed = !await view.eval("window.takeProfiles()");
        return result;
      }
    }
    class Alert {
      addAction() {}
      addCancelAction() {}
      async presentAlert() { prompts.push([this.title,this.message].join(" ")); return cancel ? -1 : 0; }
    }
    const picker = {async exportData(data,name) {
      saved.push({bytes:Buffer.from(data.getBytes()), name});
      return ["/local/" + name];
    }};
    const data = {fromBase64String(s) {
      const bytes = Buffer.from(s,"base64");
      return {getBytes: () => [...bytes], toBase64String: () => bytes.toString("base64")};
    }};
    try { await run(WebView,Alert,picker,data,{complete() {}},Clock,{}); }
    finally { await view?.close(); }
    if (stats.error) throw stats.error;
    assert.equal(stats.network,0,label);
    assert.ok(stats.consumed,label);
    assert.equal(stats.state,expected || cancel ? "done" : "error",label);
    if (expected || cancel) assert.match(prompts[0],/24\.12\.2026 в 10:29:00 МСК/,label);
    assert.ok(stats.max <= block,label);
    assert.doesNotMatch(stats.text + prompts.join(" "),leak,label);
    assert.equal(saved.length,expected ? 1 : 0,label);
    if (expected) {
      assert.equal(saved[0].name,"Natro-Test.mobileprovision");
      assert.ok(cms.equals(saved[0].bytes),label);
      assert.equal(stats.total,fs.statSync(file).size,label);
    }
    console.log("PASS",label,"max slice",stats.max,"read",stats.total);
    fs.unlinkSync(file);
  }
  try {
    await test("100 MiB split key",100*MiB,
      [[0,"PRIVATE_FIXTURE\n"],[block-record.indexOf("encodedProfile")-3,record]],true);
    await test("820 MiB split value",820*MiB,[[820*MiB-block-300,record]],true);
    await test("record at EOF",2*MiB,[[2*MiB-record.length,record]],true);
    await test("repeated copies",0,[[0,record.repeat(100)]],true);
    await test("valid then truncated",0,[[0,record+record.slice(0,240)]],false);
    await test("no record",0,[[0,"PRIVATE_FIXTURE"]],false);
    await test("empty file",0,[],false);
    await test("oversized profile",0,[[0,'"encodedProfile":"'+ "A".repeat(2*MiB) +'"']],false);
    await test("noncanonical padding",0,[[0,record+'{"encodedProfile":"AB=="}']],false);
    await test("49 distinct values",0,[[0,Array.from({length:49},(_,i)=>JSON.stringify({
      encodedProfile:Buffer.from([i]).toString("base64")
    })).join("\n")]],false);
    await test("key ends at boundary",0,[[block-record.indexOf('"encodedProfile"')-16,record]],true);
    await test("opening quote at boundary",0,[[block-record.indexOf(cms.toString("base64")),record]],true);
    await test("cancel export",0,[[0,record]],false,true);
    console.log("PASS",cases,browser ? "Chromium" : "Node Blob + simulated DOM");
  } finally { await browser?.close(); }
}
main().finally(() => fs.rmSync(tmp,{recursive:true,force:true}));
