#!/usr/bin/env node
"use strict";

// 明示されたケース正本と検証結果から、許可した属性だけを転記する。
const fs = require("node:fs");
const path = require("node:path");
const crypto = require("node:crypto");
const { isDeepStrictEqual } = require("node:util");
const { execFileSync } = require("node:child_process");
const { safeValue } = require("./text-safety.cjs");

const CASE_FIELDS = [
  "id",
  "title",
  "scope",
  "designSources",
  "acceptanceIds",
  "testImplementationId",
  "resultEvidence",
  "agreement",
  "execution",
  "verdict",
  "selectionStatus",
];
const VERIFICATION_FIELDS = [
  "tests",
  "failures",
  "errors",
  "skipped",
  "failed",
  "passed",
  "selection",
  "report",
  "screenshots",
];
const own = (object, key) => Object.prototype.hasOwnProperty.call(object, key);

function usage() {
  throw new Error(
    "Usage: node collect-quality-facts.cjs --case-file <JSON> --screen <name> --output <new JSON> [--verification-file <JSON> --verification-format normal|login-work-126] [--project-root <directory>]",
  );
}
function argsOf(args) {
  const options = {};
  const allowed = new Set([
    "--case-file",
    "--screen",
    "--output",
    "--verification-file",
    "--verification-format",
    "--project-root",
  ]);
  for (let i = 0; i < args.length; i += 2) {
    const key = args[i];
    if (
      !allowed.has(key) ||
      own(options, key) ||
      !args[i + 1] ||
      args[i + 1].startsWith("--")
    )
      usage();
    options[key] = args[i + 1];
  }
  if (
    !options["--case-file"] ||
    !options["--screen"] ||
    !options["--screen"].trim() ||
    !options["--output"]
  )
    usage();
  if (
    options["--verification-format"] &&
    (!options["--verification-file"] ||
      !["normal", "login-work-126"].includes(options["--verification-format"]))
  )
    usage();
  return options;
}
function inside(root, target) {
  const relative = path.relative(root, target);
  if (
    !relative ||
    relative.startsWith(".." + path.sep) ||
    relative === ".." ||
    path.isAbsolute(relative)
  )
    throw new Error("Path must be inside the project root");
  return relative.split(path.sep).join("/");
}
function load(root, input) {
  const resolved = fs.realpathSync(path.resolve(root, input));
  const relative = inside(root, resolved);
  if (!safeValue(relative)) throw new Error("Unsafe source path");
  if (
    !fs.statSync(resolved).isFile() ||
    path.extname(resolved).toLowerCase() !== ".json"
  )
    throw new Error("Input must be a JSON file");
  const bytes = fs.readFileSync(resolved);
  if (bytes.length > 20 * 1024 * 1024) throw new Error("Input exceeds 20 MiB");
  const data = JSON.parse(bytes.toString("utf8").replace(/^\uFEFF/, ""));
  if (!data || typeof data !== "object" || Array.isArray(data))
    throw new Error("Input root must be an object");
  return {
    data,
    source: {
      path: relative,
      sha256: crypto.createHash("sha256").update(bytes).digest("hex"),
    },
  };
}
function select(object, names, arraysAllowed) {
  if (!object || typeof object !== "object" || Array.isArray(object))
    throw new Error("Expected an object");
  const fields = {};
  const missingFields = [];
  const excludedFields = [];
  for (const key of names) {
    if (!own(object, key)) {
      missingFields.push(key);
      continue;
    }
    const value = object[key];
    const validScalar =
      value === null ||
      typeof value === "string" ||
      typeof value === "number" ||
      typeof value === "boolean";
    const validArray =
      arraysAllowed &&
      Array.isArray(value) &&
      value.every((v) => typeof v === "string");
    if ((!validScalar && !validArray) || !safeValue(value)) {
      excludedFields.push(key);
      continue;
    }
    fields[key] = value;
  }
  return { fields, missingFields, excludedFields };
}
function workspaceState(root) {
  const description = "収集実行時点の作業ツリー。出典作成時点ではない。";
  try {
    const run = (...args) =>
      execFileSync("git", ["-C", root, ...args], {
        encoding: "utf8",
        stdio: ["ignore", "pipe", "ignore"],
        timeout: 5000,
        maxBuffer: 10 * 1024 * 1024,
      }).trim();
    if (fs.realpathSync(run("rev-parse", "--show-toplevel")) !== root)
      return { description, commit: null, dirty: null };
    const commit = run("rev-parse", "--verify", "HEAD");
    if (!/^[a-f0-9]{40,64}$/i.test(commit)) throw new Error("Invalid commit");
    return {
      description,
      commit,
      dirty:
        run("status", "--porcelain", "--untracked-files=normal").length > 0,
    };
  } catch {
    return { description, commit: null, dirty: null };
  }
}
function collect(options) {
  if (!safeValue(options["--screen"])) throw new Error("Unsafe screen name");
  const root = fs.realpathSync(options["--project-root"] || process.cwd());
  if (!fs.statSync(root).isDirectory())
    throw new Error("Project root must be a directory");
  const input = load(root, options["--case-file"]);
  if (!Array.isArray(input.data.cases))
    throw new Error("Input cases must be an array");
  const cases = input.data.cases.map((entry, i) => ({
    pointer: `/cases/${i}`,
    ...select(entry, CASE_FIELDS, true),
  }));
  const ids = cases
    .map((entry) => entry.fields.id)
    .filter((id) => typeof id === "string" && id);
  if (new Set(ids).size !== ids.length) throw new Error("Duplicate case ID");
  const result = {
    schemaVersion: "screen-quality-facts/1",
    collection: {
      collectedAt: new Date().toISOString(),
      source: input.source,
      requestedScreen: options["--screen"],
      scopeNotice: "ケースは機能単位。各画面との対応は未確認。",
      omissionsNotice:
        "前提・入力・期待値・操作手順・コマンド等は自動収集していない。必要な場合は原資料を確認する。",
      workspace: workspaceState(root),
    },
    cases,
  };
  if (options["--verification-file"]) {
    const verification = load(root, options["--verification-file"]);
    if (options["--verification-format"] === "login-work-126") {
      const meta = select(verification.data, ["work", "recordedAt"], false);
      if (meta.fields.work !== "WORK-126")
        throw new Error("Expected WORK-126 verification record");
      if (
        typeof meta.fields.recordedAt !== "string" ||
        !meta.fields.recordedAt.trim() ||
        !["backend", "frontend", "browser"].some((key) =>
          own(verification.data, key),
        )
      )
        throw new Error("Invalid WORK-126 verification record");
      const definitions = [
        [
          "/backend",
          ["tests", "failures", "errors", "skipped", "pmd", "spotbugs"],
        ],
        [
          "/backend/coverage",
          ["instruction", "branch", "line", "complexity", "method", "class"],
        ],
        ["/frontend", ["tests", "failures", "errors", "skipped"]],
        ...["lines", "statements", "functions", "branches", "branchesTrue"].map(
          (name) => [
            `/frontend/coverage/${name}`,
            ["total", "covered", "skipped", "pct"],
          ],
        ),
        [
          "/browser",
          [
            "tests",
            "states",
            "widths",
            "zooms",
            "independentMockPixelDifference",
          ],
        ],
      ];
      const records = definitions.map(([pointer, fields]) => {
        let entry = verification.data;
        for (const segment of pointer.slice(1).split("/")) {
          if (
            !entry ||
            typeof entry !== "object" ||
            Array.isArray(entry) ||
            !own(entry, segment)
          ) {
            entry = undefined;
            break;
          }
          entry = entry[segment];
        }
        if (entry === undefined)
          return {
            pointer,
            fields: {},
            missingFields: [...fields],
            status: "未確認",
          };
        if (!entry || typeof entry !== "object" || Array.isArray(entry))
          throw new Error(`Expected an object: ${pointer}`);
        const selected = {};
        const missingFields = [];
        for (const field of fields) {
          if (!own(entry, field)) {
            missingFields.push(field);
            continue;
          }
          const value = entry[field];
          if (!(
            value === null ||
            typeof value === "number" ||
            (Array.isArray(value) && value.every((v) => typeof v === "number"))
          ))
            throw new Error(`Unsupported value type: ${pointer}/${field}`);
          selected[field] = value;
        }
        return { pointer, fields: selected, missingFields };
      });
      if (records.every((entry) => Object.keys(entry.fields).length === 0))
        throw new Error(
          "WORK-126 verification record has no supported numeric fields",
        );
      result.verification = {
        format: "login-work-126",
        source: verification.source,
        ...meta,
        records,
      };
    } else {
      const meta = select(
        verification.data,
        ["work", "feature", "completedAt", "sourceState"],
        false,
      );
      const records = [];
      const normal = verification.data.normal;
      for (const name of ["backend", "frontend", "e2e"]) {
        const pointer = `/normal/${name}`;
        if (
          !normal ||
          typeof normal !== "object" ||
          Array.isArray(normal) ||
          !own(normal, name)
        ) {
          records.push({
            pointer,
            fields: {},
            missingFields: [...VERIFICATION_FIELDS],
            status: "未確認",
          });
        } else {
          records.push({
            pointer,
            ...select(normal[name], VERIFICATION_FIELDS, true),
          });
        }
      }
      result.verification = { source: verification.source, ...meta, records };
    }
  }
  const output = path.resolve(root, options["--output"]);
  const parent = fs.realpathSync(path.dirname(output));
  const realOutput = path.join(parent, path.basename(output));
  inside(root, realOutput);
  if (
    fs.existsSync(realOutput) ||
    (() => {
      try {
        fs.lstatSync(realOutput);
        return true;
      } catch (e) {
        if (e.code === "ENOENT") return false;
        throw e;
      }
    })()
  ) {
    if (!fs.lstatSync(realOutput).isFile())
      throw new Error("Output already exists and is not a regular file");
    let old;
    try {
      old = JSON.parse(fs.readFileSync(realOutput, "utf8"));
    } catch {
      throw new Error("Output already exists; refusing to overwrite");
    }
    const oldComparable = structuredClone(old);
    const newComparable = structuredClone(result);
    const oldWorkspace = oldComparable?.collection?.workspace;
    if (
      !oldWorkspace ||
      oldWorkspace.description !== result.collection.workspace.description ||
      !(
        oldWorkspace.commit === null ||
        /^[a-f0-9]{40,64}$/i.test(oldWorkspace.commit)
      ) ||
      !(oldWorkspace.dirty === null || typeof oldWorkspace.dirty === "boolean")
    )
      throw new Error("Existing output has an invalid workspace snapshot");
    delete oldComparable.collection.collectedAt;
    delete oldComparable.collection.workspace;
    delete newComparable.collection.collectedAt;
    delete newComparable.collection.workspace;
    if (!isDeepStrictEqual(oldComparable, newComparable))
      throw new Error(
        "Output already exists with different content; refusing to overwrite",
      );
    console.log("Unchanged: reused existing output");
    return;
  }
  fs.writeFileSync(realOutput, JSON.stringify(result, null, 2) + "\n", {
    flag: "wx",
  });
  console.log("Collected facts:", inside(root, realOutput));
}
try {
  collect(argsOf(process.argv.slice(2)));
} catch (error) {
  console.error(error.message);
  process.exitCode = 1;
}
