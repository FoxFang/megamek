// Run against a disposable server already in a solo match. No orders are submitted.
// node live/tests/tactical_ui.mjs <debug-port> <TTC-port>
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
  await evaluate(`window.camera = () => [mapViewport.scrollLeft, mapViewport.scrollTop, board.offsetWidth, board.offsetHeight];
    q('game-next').click(); q('map-center').click()`);
  const before = await evaluate("camera()");
  for (const id of ["show-units", "game-log", "game-phase", "game-menu"]) {
    await evaluate("q('" + id + "').click()");
    assert(await evaluate("q('game-panel').open"));
    assert.deepEqual(await evaluate("camera()"), before);
    await evaluate("q('close-game-panel').click()");
  }
  await evaluate("q('radar-hud').click()");
  assert(await evaluate("q('radar').open && q('radar-map').width > 0"));
  await evaluate("q('radar').close()");
  assert.deepEqual(await evaluate("camera()"), before);
  await evaluate("q('game-menu').click(); q('surrender-hud').click()");
  assert(await evaluate("q('surrender-dialog').open"));
  await evaluate("q('surrender-dialog').close(); q('game-panel').close()");
  for (const [w,h] of [[1440,900],[1024,768],[768,1024],[390,844],[844,390]]) {
    await viewport(w,h);
    await until("q('map-viewport').clientHeight === innerHeight && q('map-viewport').clientWidth === innerWidth");
    const bad = await evaluate(`[...document.querySelectorAll('.plate button, button.plate')]
      .filter(b => b.offsetWidth && (b.offsetWidth < 44 || b.offsetHeight < 44 ||
        b.getBoundingClientRect().right > innerWidth + 1 || b.getBoundingClientRect().bottom > innerHeight + 1))
      .map(b => b.id)`);
    assert.deepEqual(bad, [], w + "x" + h + " HUD bounds");
  }
  await call("Input.dispatchKeyEvent", { type: "keyDown", key: "h" });
  assert(await evaluate("!q('restore-hud').hidden && !q('game-orders').offsetWidth"));
  await call("Network.enable");
  await call("Network.setBlockedURLs", { urls: ["*/api/state*"] });
  await until("q('game-warning').offsetWidth > 0");
  await call("Network.setBlockedURLs", { urls: [] });
  await until("q('game-warning').hidden");
  await call("Input.dispatchKeyEvent", { type: "keyDown", key: "Escape" });
  assert(await evaluate("q('restore-hud').hidden"));
  console.log("HUD bounds, camera stability, panels, surrender prompt, shortcuts and reconnect passed");
} finally {
  await closeTab();
}
