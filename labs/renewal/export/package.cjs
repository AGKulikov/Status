"use strict";
// Build a local Scriptable import, never bundle profiles or logs.
const fs = require("node:fs"), path = require("node:path");
const script = fs.readFileSync(path.join(__dirname, "Natro-Profile.js"), "utf8");
const exported = {
  name: "Natro Profile",
  icon: {color:"blue", glyph:"file-alt"},
  always_run_in_app: true,
  share_sheet_inputs: [],
  script
};
const out = path.join(process.argv[2] || ".", "Natro-Profile.scriptable");
fs.writeFileSync(out, JSON.stringify(exported, null, 2) + "\n", {flag:"wx"});
if (JSON.parse(fs.readFileSync(out, "utf8")).script !== script) throw Error("Import mismatch");
