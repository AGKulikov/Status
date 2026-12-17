"use strict";
// Packages only project source under this directory. No runtime dependencies.
const fs = require("node:fs"), path = require("node:path");
const read = name => fs.readFileSync(path.join(__dirname, name), "utf8");
let script = read("Natro-Profile.js");
const large = process.argv.includes("--xl");
if (large) {
  // Swap out the small-file picker. Both editions use the same profile
  // validation, date checks, confirmation and export, with no external code.
  const start = script.indexOf("async function run() {");
  const end = script.indexOf("async function inspectProfiles(log) {");
  const wrapper = read("large.js");
  if (start < 0 || end <= start || !wrapper.includes("/*PAGE*/")) throw Error("Source mismatch");
  script = script.slice(0, start) +
    wrapper.replace("/*PAGE*/", () => JSON.stringify(read("reader.html"))) +
    "\n" + script.slice(end);
  if (script.includes("readString(") || script.includes("FileManager.")) throw Error("Whole file access");
}
const exported = {
  name: large ? "Natro Profile XL" : "Natro Profile",
  icon: {color:"blue", glyph:"file-alt"},
  always_run_in_app: true,
  share_sheet_inputs: [],
  script
};
const out = path.join(process.argv[2] || ".", exported.name.replace(/ /g, "-") + ".scriptable");
fs.writeFileSync(out, JSON.stringify(exported, null, 2) + "\n", {flag:"wx"});
if (JSON.parse(fs.readFileSync(out, "utf8")).script !== script) throw Error("Import mismatch");
