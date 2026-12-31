#!/usr/bin/env node
// Regenerates the app dropdown in the issue templates from the patch sources.
// Usage: node tools/issue-templates.mjs [--check]

import { readdirSync, readFileSync, statSync, writeFileSync } from "node:fs";
import { dirname, join } from "node:path";
import { fileURLToPath } from "node:url";

const repoRoot = join(dirname(fileURLToPath(import.meta.url)), "..");
const patchesDir = join(repoRoot, "patches", "src", "main", "kotlin", "app", "brokenn", "patches");
const templates = ["bug_report.yml", "feature_request.yml"].map((name) =>
  join(repoRoot, ".github", "ISSUE_TEMPLATE", name),
);

const START = "# apps:start";
const END = "# apps:end";

function supportedApps() {
  const names = new Set();
  for (const entry of readdirSync(patchesDir)) {
    const constants = join(patchesDir, entry, "shared", "Constants.kt");
    let source;
    try {
      source = readFileSync(constants, "utf8");
    } catch {
      continue;
    }
    for (const match of source.matchAll(/name\s*=\s*"([^"]+)"/g)) names.add(match[1]);
  }
  return [...names].sort((a, b) => a.localeCompare(b, "en", { sensitivity: "base" }));
}

function render(text, apps) {
  const start = text.indexOf(START);
  const end = text.indexOf(END);
  if (start < 0 || end < 0 || end < start) throw new Error(`missing ${START} / ${END} markers`);

  const head = text.slice(0, start + START.length);
  const tail = text.slice(end);
  const body = apps.map((app) => `\n        - ${app}`).join("");
  return `${head}${body}\n        ${tail}`;
}

const apps = supportedApps();
if (apps.length === 0) throw new Error("no apps found in the patch sources");

const check = process.argv.includes("--check");
let stale = 0;

// Templates are compared and written with LF so a Windows checkout (CRLF) is not "stale".
const read = (file) => readFileSync(file, "utf8").replace(/\r\n/g, "\n");

for (const file of templates) {
  const current = read(file);
  const next = render(current, apps);
  if (current === next) continue;

  if (check) {
    stale += 1;
    console.error(`stale: ${file}`);
    continue;
  }
  writeFileSync(file, next);
  console.log(`updated: ${file}`);
}

if (check && stale > 0) {
  console.error("Run `node tools/issue-templates.mjs` and commit the result.");
  process.exit(1);
}

if (!check) console.log(`${apps.length} apps`);
