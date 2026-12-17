// Natro Test • локальный экспорт для Scriptable.
// Нет сети, буфера обмена или фонового запуска. Подпись проверяет Lab 0.3.0.
const BASELINE = Date.parse("2026-12-24T04:55:46Z");
const LIMIT = 1024 * 1024;

function check(ok) {
  if (!ok) throw new Error("format");
}

// Read only the encapsulated XML in CMS SignedData. Skip opaque certificates
// and signer infos. Support streaming BER as well as definite-length DER.
function content(bytes) {
  const b = bytes;
  check(b.length > 0 && b.length <= LIMIT);
  let pos = 0, budget = 2048;
  function node(tag, depth = 0) {
    check(--budget >= 0 && depth < 12 && pos + 2 <= b.length);
    check(b[pos++] === tag);
    const n = b[pos++];
    if (n === 128) {
      check(tag & 32);
      const from = pos;
      while (pos < b.length && b[pos] !== 0) node(b[pos], depth + 1);
      const end = pos;
      check(b[pos++] === 0 && b[pos++] === 0);
      return {from, end, next:pos};
    }
    let length = n;
    if (n > 128) {
      check(n <= 132 && pos + n - 128 <= b.length);
      length = 0;
      for (let i=128; i<n; i++) length = length * 256 + b[pos++];
    }
    const from = pos;
    pos += length;
    check(pos <= b.length);
    return {from, end:pos, next:pos};
  }
  function inside(container, read) {
    pos = container.from;
    read();
    check(pos === container.end);
    pos = container.next;
  }
  function oid(last) {
    const n = node(6);
    check(b.slice(n.from, n.end).join(",") === "42,134,72,134,247,13,1,7," + last);
  }
  let xml = "";
  function octets(depth) {
    check(depth < 8);
    if (b[pos] === 36) {
      const sequence = node(36);
      inside(sequence, () => { while (pos < sequence.end) octets(depth+1); });
    } else {
      const chunk = node(4);
      for (let i=chunk.from; i<chunk.end; i+=4096) {
        xml += String.fromCharCode(...b.slice(i, Math.min(chunk.end, i+4096)));
      }
    }
  }
  function signedData() {
    node(2);
    node(49);
    inside(node(48), () => {
      oid(1);
      inside(node(160), () => octets(0));
    });
    const certs = node(160);
    check(certs.end > certs.from);
    const signers = node(49);
    check(signers.end > signers.from);
  }
  inside(node(48), () => {
    oid(2);
    inside(node(160), () => inside(node(48), signedData));
  });
  check(pos === b.length);
  return xml;
}

// Restricted plist reader. Only use ASCII values relevant to the preview.
// No XML entity expansion or evaluation of values supplied by the file.
function plist(text) {
  let remaining = 8192;
  const src = text.replace(/^\s*<\?xml[^>]*\?>\s*/, "")
    .replace(/^\s*<!DOCTYPE plist PUBLIC [^<>\[\]]*>\s*/, "").trim();
  const token = /\s*<(\/)?([a-z]+)\s*(\/)?>/y;
  const opening = /^<plist(?:\s+version="1\.0")?>/;
  const start = opening.exec(src);
  check(start);
  let at = start[0].length;
  function item(depth, wanted) {
    check(depth <= 18 && --remaining > 0);
    token.lastIndex = at;
    const t = token.exec(src);
    check(t && !t[1]);
    at = token.lastIndex;
    const name = t[2], empty = !!t[3];
    check(wanted ? name === wanted : name !== "key");
    if (name === "true" || name === "false") {
      check(empty);
      return name === "true";
    }
    const close = "</" + name + ">";
    if (name === "dict" || name === "array") {
      const dict = name === "dict", result = dict ? Object.create(null) : [];
      if (empty) return result;
      while (at < src.length) {
        while (at < src.length && /\s/.test(src[at])) at++;
        if (src.startsWith(close, at)) { at += close.length; return result; }
        if (dict) {
          const key = item(depth + 1, "key");
          check(key.length && key.length <= 512 && !(key in result));
          result[key] = item(depth + 1);
        } else result.push(item(depth + 1));
      }
      check(false);
    }
    check(["string","key","data","date","integer","real"].includes(name));
    if (empty) return "";
    const end = src.indexOf("<", at);
    check(end >= at && src.startsWith(close, end));
    const value = src.slice(at,end);
    at = end + close.length;
    if (name === "date") {
      check(/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\dZ$/.test(value));
      const time = Date.parse(value);
      check(new Date(time).toISOString() === value.replace("Z",".000Z"));
      return time;
    }
    return name === "key" || name === "string" ? value : null;
  }
  const result = item(0,"dict");
  check(src.slice(at).trim() === "</plist>");
  return result;
}

function info(encoded) {
  check(encoded.length <= 4*Math.ceil(LIMIT/3) && encoded.length % 4 === 0);
  const data = Data.fromBase64String(encoded);
  check(data && data.toBase64String() === encoded);
  const p = plist(content(data.getBytes()));
  const ent = p.Entitlements;
  function code(field) {
    check(Array.isArray(field) && field.length === 1 && typeof field[0] === "string"
      && /^[A-Z0-9]{10}$/.test(field[0]));
    return field[0];
  }
  const team = code(p.TeamIdentifier), prefix = code(p.ApplicationIdentifierPrefix);
  const app = ent["application-identifier"];
  const base = prefix + ".ru.natro.installtest";
  if (app !== base && app !== base + "." + team) return null;
  check(Array.isArray(p.Platform) && p.Platform.includes("iOS") && !p.ProvisionsAllDevices);
  check(ent["com.apple.developer.team-identifier"] === team && ent["get-task-allow"] === true);
  check(typeof p.UUID === "string" && /^[\da-f]{8}-(?:[\da-f]{4}-){3}[\da-f]{12}$/i.test(p.UUID));
  const created = p.CreationDate, expires = p.ExpirationDate;
  check(Number.isFinite(created) && Number.isFinite(expires) && created < expires);
  return {team, app, data, created, expires, uuid:p.UUID.toLowerCase()};
}

function select(log) {
  const fields = /"encodedProfile"\s*:/g;
  const value = /\s*"([A-Za-z0-9+/]+={0,2})"/y;
  let selected = null, count = 0, total = 0;
  const ids = new Map(), seen = [];
  while (fields.exec(log)) {
    check(++count <= 48);
    value.lastIndex = fields.lastIndex;
    const part = value.exec(log);
    check(part && (total += part[1].length) <= 6 * LIMIT);
    fields.lastIndex = value.lastIndex;
    const row = info(part[1]);
    if (!row) continue;
    if (ids.has(row.uuid)) {
      check(ids.get(row.uuid) === part[1]);
      continue;
    }
    ids.set(row.uuid, part[1]);
    for (const prior of seen) {
      check(prior.team === row.team && prior.app === row.app);
      check((row.created > prior.created && row.expires > prior.expires)
         || (row.created < prior.created && row.expires < prior.expires));
    }
    seen.push(row);
    if (!selected || row.created > selected.created) selected = row;
  }
  return selected;
}

function moscow(time) {
  const [date, clock] = new Date(time + 10800000).toISOString().split("T");
  return date.split("-").reverse().join(".") + " в " + clock.slice(0,8) + " МСК";
}

async function dialog(title, message, action) {
  const alert = new Alert();
  alert.title = title;
  alert.message = message;
  alert.addAction(action || "Закрыть");
  if (action) alert.addCancelAction("Отмена");
  return await alert.presentAlert() === 0;
}

async function run() {
  if (!await dialog("Профиль Natro Test",
    "Отключи SideSign Verbose Logging. Выбери последний console…log в «На iPhone → SideStore → ConsoleLogs». Журнал обрабатывается на телефоне. Никому его не пересылай.",
    "Выбрать журнал")) return;
  let path;
  try { path = await DocumentPicker.openFile(); } catch (_) { return; }
  if (Array.isArray(path)) path = path.length === 1 ? path[0] : null;
  if (!path || typeof path !== "string") return;
  if (!/^(?:.*\/)?console[^/]*\.log$/i.test(path))
    return dialog("Нужен журнал SideStore", "Выбери файл console…log из папки ConsoleLogs.");
  const fm = FileManager.local();
  const size = fm.fileSize(path); // Scriptable reports kilobytes.
  if (!Number.isFinite(size) || size < 0 || size > 16384)
    return dialog("Файл недоступен или велик", "Выбери локальный журнал до 16 МБ.");
  const log = fm.readString(path);
  if (!log || log.length > 16 * LIMIT)
    return dialog("Не удалось прочитать журнал", "Проверь выбранный файл на iPhone.");
  return await inspectProfiles(log);
}

async function inspectProfiles(log) {
  let row;
  try { row = select(log); }
  catch (_) {
    return dialog("Экспорт остановлен", "Данные неполные, неоднозначные или формат отличается. Не отправляй журнал. Ничего не сохранено.");
  }
  if (!row) return dialog("Профиль не найден",
    "В журнале нет подходящего профиля Natro Test. Проверь время файла. Не отправляй журнал.");
  const now = Date.now();
  const dates = "Создан " + moscow(row.created) + ".\nДействует до " + moscow(row.expires) + ".";
  if (row.expires <= Math.max(BASELINE,now) || row.created > now + 300000)
    return dialog("Проверь срок", dates + "\nСрок не вырос относительно исходной даты, уже истёк или часы расходятся. Файл не сохранён.");
  if (!await dialog("Найден Natro Test", dates +
    "\n\nСохрани только в «На iPhone». Подпись и совместимость проверит Lab. Сам скрипт ничего не устанавливает.",
    "Сохранить профиль")) return;
  const saved = await DocumentPicker.exportData(row.data, "Natro-Test.mobileprovision");
  if (saved && saved.length)
    await dialog("Файл экспортирован", "Проверь Natro-Test.mobileprovision в «Файлах». Передавай на магнитолу только этот файл. Убедись, что подробный журнал отключён.");
}

try { await run(); }
catch (_) { await dialog("Операция прервана", "Проверь выбор файла и папку «На iPhone». Не пересылай журнал."); }
Script.complete();
