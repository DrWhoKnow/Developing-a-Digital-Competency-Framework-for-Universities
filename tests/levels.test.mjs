// Chạy: node --test tests/
import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import { test } from "node:test";
import vm from "node:vm";

const line = (file, start) => {
  const found = readFileSync(new URL(`../frontend/${file}`, import.meta.url), "utf8").split(/\r?\n/).find((l) => l.startsWith(start));
  assert.ok(found, `${file} không còn dòng ${start}`);
  return found;
};
const source = [line("api.js", "const toLevels"), line("views.js", "const levelOf"), line("framework.js", "const levelRange")].join("\n");

function levels(...points) {
  const context = { input: points.map((minPoints) => ({ minPoints, name: `M${minPoints}` })) };
  vm.runInNewContext(`${source}\nvar LEVELS = toLevels(input); var of = (s) => levelOf(s)[2]; var ranges = LEVELS.map(levelRange);`, context);
  return context;
}

test("mức bắt đầu từ 100 điểm được nhận đúng", () => {
  const { of, ranges } = levels(0, 50, 90, 100);
  assert.equal(of(100), "M100");
  assert.equal(of(99), "M90");
  assert.deepEqual([...ranges], ["0–49", "50–89", "90–99", "100"]);
});

test("khung thường: mức cuối gồm cả 100", () => {
  const { of, ranges } = levels(0, 50, 90);
  assert.equal(of(100), "M90");
  assert.equal(of(0), "M0");
  assert.deepEqual([...ranges], ["0–49", "50–89", "90–100"]);
});
