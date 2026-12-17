// Run against an idle local TTC setup server with Solo Practice enabled.
// Install Playwright and its WebKit browser, then node live/tests/ipad_ui.cjs <port>
const assert = require("node:assert/strict");
const { webkit, devices } = require("playwright");

async function check() {
  const port = Number(process.argv[2]);
  assert(port > 0 && port <= 65535);
  const url = "http://127.0.0.1:" + port;
  const audio = url + "/assets/TTC-Fox-Cadence.mp3";
  const probe = await fetch(audio, { headers: { Range: "bytes=0-1" } });
  assert.equal(probe.status, 206);
  assert.match(probe.headers.get("content-range"), /^bytes 0-1\/\d+$/);
  assert.equal((await probe.arrayBuffer()).byteLength, 2);

  const browser = await webkit.launch();
  try {
    const page = await browser.newPage({ ...devices["iPad (gen 7)"], serviceWorkers: "block" });
    const errors = [];
    page.on("pageerror", error => errors.push(error.message));
    let fail;
    const pending = new Promise(resolve => { fail = resolve; });
    await page.route("**/api/maps", async route => {
      await pending;
      await route.fulfill({ status: 503, json: { error: "Test outage" } });
    }, { times: 1 });
    await page.goto(url);
    await page.tap("#startup-continue");
    await page.waitForFunction(() => document.querySelector("audio").currentTime > 0);
    await page.tap("#launcher-new");
    await page.tap("#host-map-picker [data-board-mode]");
    await page.tap('#map-formats [value="BattleMats"]');
    await page.waitForSelector("#map-formats", { state: "hidden" });
    assert(await page.locator("#match-host-form button[type=submit]").isDisabled());
    fail();
    await page.tap("#host-map-picker [data-board-status] button");
    await page.waitForSelector("#host-map-picker [data-board-first]:enabled");
    assert(await page.locator("#match-host-form button[type=submit]").isEnabled());
    assert(await page.evaluate(() => document.querySelector("audio").paused));
    await page.setViewportSize({ width: 1024, height: 768 });
    await page.tap("#host-map-picker [data-board-mode]");
    await page.tap('#map-formats [value="Multi-map"]');
    await page.waitForSelector("#host-map-picker [data-board-sheets] select >> nth=1");
    await page.tap("#launcher-back");
    await page.tap("#launcher-solo");
    await page.tap("#setup-map-picker [data-board-mode]");
    await page.tap('#map-formats [value="Paper map sheets"]');
    await page.waitForSelector("#setup-map-picker [data-board-first]:enabled");
    assert.deepEqual(errors, []);
    console.log("WebKit music, hosted map retry, multi-map and solo setup passed");
  } finally {
    await browser.close();
  }
}

check().catch(error => { console.error(error); process.exitCode = 1; });
