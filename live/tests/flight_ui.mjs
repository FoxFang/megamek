// Submits a move in a disposable solo space match with a Sabre at (16,32) facing north at velocity 2.
// node live/tests/flight_ui.mjs <debug-port> <TTC-port>
import assert from "node:assert/strict";
import { call, evaluate, until, viewport, closeTab, port } from "./browser.mjs";

try {
  await viewport(1440, 900);
  await call("Page.navigate", { url: "http://127.0.0.1:" + port });
  await until("document.querySelector('#startup-continue')?.hidden === false");
  await evaluate(`window.q = id => document.getElementById(id);
    q('startup-continue').click();
    if (!q('launcher-resume').hidden) q('launcher-resume').click()`);
  await until("!q('tactical').hidden && q('units').children.length > 0");
  assert(await evaluate("state.snapshot.units.some(u => u.friendly && u.x===16 && u.y===32 && u.facing===0 && u.movement?.flight?.space && u.movement.flight.velocity===2)"));
  await evaluate(`q("units").querySelector("button").click();
    window.flightControl = text => [...q("weapons-panel").querySelectorAll("button")].find(b => b.textContent === text);
    q("mvnt").click()`);
  await until("flightControl('Forward') && !plottingMove");
  assert(await evaluate("flightControl('Commit flight').disabled"));
  await evaluate("flightControl('Forward').click()");
  await until("!plottingMove && movePreview?.flight.remaining === 1");
  assert(await evaluate("flightControl('Commit flight').disabled"));
  await evaluate("flightControl('Forward').click()");
  await until("!plottingMove && !flightControl('Commit flight').disabled");
  await evaluate("flightControl('Commit flight').click()");
  await until("q('move-review').open");
  await evaluate("q('move-review').querySelector('button[value=confirm]').click()");
  await until("state.snapshot.units.some(u=>u.friendly && u.y===30)");
  console.log("Two flight steps, velocity gate and committed destination passed");
} finally {
  await closeTab();
}
