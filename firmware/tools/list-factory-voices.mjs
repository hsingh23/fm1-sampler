// SPDX-License-Identifier: GPL-3.0-only WITH GPL-3.0-linking-exception
// Print the factory voice names of an M-VAVE FM-1 firmware package (.fwsc), one per line: "001 NAME".
// node tools/list-factory-voices.mjs sdk/firmware/FM-1_015.fwsc
// The factory bank is DX7 VMEM: 128 bytes per voice, the name in bytes 118..127. Only packages that carry a "USR" bank have one:
// V15 does; the official V16 package does not (it updates the firmware and keeps the sounds already on the FM-1, i.e. V15's).
import fs from 'node:fs';
import '../sdk/WebUpdate.js';
let raw;
try { raw = FM1Web.inspectPackage(new Uint8Array(fs.readFileSync(process.argv[2])), true).factory; }
catch (e) { console.error('no factory sound bank in this package (' + e.message + '); V16 keeps the V15 bank: use FM-1_015.fwsc'); process.exit(1); }
for (let v = 0; v < raw.length / 128; v++) {
  const name = String.fromCharCode(...raw.slice(v * 128 + 118, v * 128 + 128)).replace(/[^\x20-\x7e]/g, ' ').trimEnd();
  console.log(String(v + 1).padStart(3, '0') + ' ' + name);
}
