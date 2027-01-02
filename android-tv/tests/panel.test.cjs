const { test } = require("node:test");
const assert = require("node:assert/strict");
const { JSDOM } = require("jsdom");
const { readFileSync, mkdtempSync, rmSync } = require("node:fs");
const { join, resolve } = require("node:path");
const { tmpdir } = require("node:os");
const { execFileSync } = require("node:child_process");

test("offline TV settings use one message port and retain focus after native updates", async (t) => {
  const dir = mkdtempSync(join(tmpdir(), "tv-panel-"));
  t.after(() => rmSync(dir, { recursive: true, force: true }));
  execFileSync(process.execPath, ["android-tv/ui/build.mjs", dir], {
    cwd: resolve(__dirname, "../.."),
    stdio: "pipe",
  });
  const html = readFileSync(join(dir, "tv-menu.html"), "utf8");
  const dom = new JSDOM(html, {
    runScripts: "outside-only",
    url: "https://panel.invalid/",
    pretendToBeVisual: true,
  });
  t.after(() => dom.window.close());
  const w = dom.window,
    d = w.document;
  assert.equal(d.querySelectorAll("script[src],link[href],iframe").length, 0);
  w.HTMLElement.prototype.scrollIntoView = () => {};
  w.HTMLElement.prototype.getBoundingClientRect = () => ({
    width: 100,
    height: 40,
    top: 0,
    bottom: 40,
    left: 0,
    right: 100,
  });
  const messages = [];
  const port = {
    postMessage(value) {
      messages.push(value);
    },
  };
  w.eval(d.querySelector("script").textContent);
  w.dispatchEvent(new w.MessageEvent("message", { data: "tv-panel", ports: [port] }));
  assert.deepEqual(messages, ["ready"]);
  const state = { version: "test", accent: 0, scale: 100, font: 0, paint: true, motion: true, player: {} };
  const send = (data) => port.onmessage({ data });
  const frame = () => new Promise((resolve) => w.requestAnimationFrame(resolve));
  send(JSON.stringify(state));
  for (let i = 0; i < 20 && !messages.includes("painted"); i++) await frame();
  assert.ok(messages.includes("painted"));
  assert.equal(d.activeElement.id, "ymtv-tab-theme");
  send("ArrowRight");
  send("Select");
  assert.equal(messages.at(-1), "color0");
  send("BrowserBack");
  send("ArrowDown");
  await frame();
  send("ArrowRight");
  send("Select");
  assert.equal(messages.at(-1), "font");
  state.font = 1;
  send(JSON.stringify(state));
  await frame();
  assert.match(d.activeElement.textContent, /Системный/);
  send("BrowserBack");
  send("BrowserBack");
  assert.equal(messages.at(-1), "close");
});
