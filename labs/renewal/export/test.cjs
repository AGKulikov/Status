"use strict";
// Run the unmodified Scriptable source against synthetic, disposable CMS files.
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");
const os = require("node:os");
const {execFileSync} = require("node:child_process");
const AsyncFunction = Object.getPrototypeOf(async function () {}).constructor;
const run = new AsyncFunction("Alert", "FileManager", "DocumentPicker", "Data", "Script", "Date", "console",
  fs.readFileSync(path.join(__dirname, "Natro-Profile.js"), "utf8"));
const now = Date.parse("2026-12-17T07:30:00Z");
const day = 86400000;
class Clock extends Date {
  constructor(...args) { super(...(args.length ? args : [now])); }
  static now() { return now; }
}
const iso = ms => new Date(ms).toISOString().replace(".000Z", "Z");
const tmp = fs.mkdtempSync(path.join(os.tmpdir(), "natro-export-"));
const ssl = (args, input) => execFileSync("openssl", args, {cwd: tmp, input, stdio: ["pipe", "pipe", "pipe"]});
function profile({team = "ABCDE12345", app = "ru.natro.installtest", start = now - 60000,
                  end = start + 7 * day, stream = false, extra = "", seq = 1, tail = ""} = {}) {
  const xml = `<?xml version="1.0" encoding="UTF-8"?>
<!DOCTYPE plist PUBLIC "-//Apple//DTD PLIST 1.0//EN" "http://www.apple.com/DTDs/PropertyList-1.0.dtd">
<plist version="1.0"><dict>
<key>UUID</key><string>589D313C-2222-431A-9933-ABCD1234FED${seq}</string>
<key>CreationDate</key><date>${iso(start)}</date>
<key>ExpirationDate</key><date>${iso(end)}</date>
<key>TeamIdentifier</key><array><string>${team}</string></array>
<key>ApplicationIdentifierPrefix</key><array><string>${team}</string></array>
<key>Platform</key><array><string>iOS</string></array>
<key>Entitlements</key><dict>
  <key>application-identifier</key><string>${team}.${app}.${team}</string>
  <key>com.apple.developer.team-identifier</key><string>${team}</string>
  <key>get-task-allow</key><true/>
</dict>${extra}
<key>Name</key><string>${"X".repeat(5000)}</string>
</dict></plist>${tail}`;
  return ssl(["cms", "-sign", "-binary", "-nodetach", "-outform", "DER", "-signer", "cert.pem",
    "-inkey", "key.pem", ...(stream ? ["-stream"] : [])], xml);
}
const log = bytes => "[SideSign] sendRequest response: " + JSON.stringify({
  resultCode: 0, provisioningProfile: {encodedProfile: bytes.toString("base64")}
}, null, 2) + "\n";
let cases = 0;
async function check(label, body, expected, {cancel = -1, error, kb, file = "/SideStore/ConsoleLogs/console-1.log"} = {}) {
  const text = "DO_NOT_DISPLAY\n" + body;
  const exports = [], messages = [], reads = [];
  class Alert {
    addAction() {}
    addCancelAction() {}
    async presentAlert() {
      messages.push([this.title, this.message].join(" "));
      return messages.length === cancel ? -1 : 0;
    }
  }
  const files = {local: () => ({
    fileSize: () => kb ?? Buffer.byteLength(text) / 1024,
    readString(p) {
      reads.push(p);
      if (error === "read") throw Error("DO_NOT_DISPLAY");
      return text;
    }
  })};
  const picker = {
    openFile: async () => file,
    async exportData(data, name) {
      if (error === "save") throw Error("DO_NOT_DISPLAY");
      exports.push({bytes: Buffer.from(data.getBytes()), name});
      return ["/local/" + name];
    }
  };
  const data = {fromBase64String(s) {
    const bytes = Buffer.from(s, "base64");
    return {getBytes: () => [...bytes], toBase64String: () => bytes.toString("base64")};
  }};
  await run(Alert, files, picker, data, {complete() {}}, Clock, {});
  assert.deepEqual(reads, cancel === 1 || kb || !file.endsWith(".log") ? [] : [file], label);
  assert.equal(exports.length, expected ? 1 : 0, label);
  if (expected) {
    assert.equal(exports[0].name, "Natro-Test.mobileprovision", label);
    assert.ok(exports[0].bytes.equals(expected), label);
    assert.match(messages[1], /24\.12\.2026 в 10:29:00 МСК/, label);
  }
  assert.doesNotMatch(messages.join(" "), /DO_NOT_DISPLAY|ABCDE12345|589D313C|encodedProfile|"resultCode"/, label);
  cases++;
}
async function main() {
  ssl(["req", "-x509", "-newkey", "ec", "-pkeyopt", "ec_paramgen_curve:P-256", "-nodes",
    "-days", "2", "-subj", "/CN=Offline test", "-keyout", "key.pem", "-out", "cert.pem"]);
  const der = profile(), ber = profile({stream: true});
  const good = log(der), other = log(profile({app: "ru.natro.kx11ancshelper"}));
  await check("DER", good, der);
  await check("BER segmented", log(ber), ber);
  await check("unrelated profiles", other + good + other, der);
  await check("same bytes twice", good + good, der);
  const older = {start: now - 3600000, seq: 2};
  await check("newest last", log(profile(older)) + good, der);
  await check("newest first", good + log(profile(older)), der);
  const conflict = log(profile({...older, seq: 3, start: older.start - 1000,
    end: older.start + 7 * day}));
  await check("older conflict with newest first", good + log(profile(older)) + conflict);
  await check("older conflict with newest last", conflict + log(profile(older)) + good);
  await check("ambiguous expiry", good + log(profile({...older, end: now + 7 * day})));
  await check("same expiry", good + log(profile({...older, end: now - 60000 + 7 * day})));
  await check("same UUID with distinct content", good + log(ber));
  await check("two teams", good + log(profile({...older, team: "UVWXY67890"})));
  await check("helper", other);
  await check("near match", log(profile({app: "ru.natro.installtest.extra"})));
  await check("expired", log(profile({start: now - 8 * day})));
  await check("baseline", log(profile({start: Date.parse("2026-12-17T04:55:46Z")})));
  await check("not yet issued", log(profile({start: now + day})));
  await check("no data", "Empty log");
  await check("cut log", good.slice(0, 300));
  await check("valid then cut", good + good.slice(0, 300));
  await check("duplicate field", log(profile({extra: "<key>UUID</key><string>other</string>"})));
  await check("trailing XML", log(profile({tail: "<plist><dict/></plist>"})));
  const extra = "<key>DER-Encoded-Profile</key><data>YWJjZA==</data>";
  const binaryField = profile({extra});
  await check("additional plist data", log(binaryField), binaryField);
  await check("bounded count", good.repeat(49));
  await check("trailing data", log(Buffer.concat([der, Buffer.from("DO_NOT_DISPLAY")])));
  await check("truncated CMS", log(der.subarray(0, -16)));
  await check("plain text", log(Buffer.from("DO_NOT_DISPLAY")));
  await check("file too large", good, null, {kb: 1000000});
  await check("wrong filename", good, null, {file: "/SideStore/ConsoleLogs/console-1.txt"});
  await check("cancel input", good, null, {cancel: 1});
  await check("cancel export", good, null, {cancel: 2});
  await check("read error", good, null, {error: "read"});
  await check("save error", good, null, {error: "save"});
  console.log(`PASS: ${cases} simulated Scriptable cases`);
}
main().finally(() => fs.rmSync(tmp, {recursive: true, force: true}));
