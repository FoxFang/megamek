// Run via TTC_NATIVE_UI_DEBUG in the native hosted test with a disposable browser profile.
import assert from "node:assert/strict";
import { call, evaluate, until, viewport, closeTab, port } from "./browser.mjs";

const url = "http://127.0.0.1:" + port;
const [phase, x, y] = process.argv.slice(4);
const name = "ttc_seat";
let installed = false;
try {
  assert(process.env.TTC_TEST_SEAT);
  await call("Network.enable");
  await call("Network.setCacheDisabled", {cacheDisabled: true});
  const existing = await call("Network.getCookies", {urls: [url]});
  assert(!existing.cookies.some(cookie => cookie.name === name), "Use an empty browser profile");
  await call("Network.setCookie", {url, name, value: process.env.TTC_TEST_SEAT, httpOnly: true, sameSite: "Strict"});
  installed = true;
  await viewport(phase === "TARGETING" ? 1440 : 390, phase === "TARGETING" ? 900 : 844);
  await call("Page.navigate", {url});
  await until("document.querySelector('#startup-continue')?.hidden === false");
  await evaluate("window.q = id => document.getElementById(id); q('startup-continue').click()");
  if (phase === "ARTILLERY") {
    await until("!q('tactical').hidden || !q('launcher-resume').hidden");
    await evaluate("if (q('tactical').hidden) q('launcher-resume').click()");
    await until("state?.artilleryCards?.length === 2 && !strikeHud.hidden");
    await evaluate("strikeHud.click()");
    await until("supportDialog.open && !artilleryPicker.hidden && artilleryPicker.options.length===2");
    await evaluate("artilleryPicker.value='1'; artilleryPicker.dispatchEvent(new Event('change'))");
    await until("state.artillery.slot===1 && !supportSelect.hidden");
    await evaluate("supportSelect.click(); pickHex(" + x + "," + y + ")");
    await until("strikeDialog.open");
    assert(await evaluate("strikeDraft.slot===1 && strikeDraft.x===" + x + " && strikeDraft.y===" + y));
    console.log("Second artillery purchase selected and previewed");
  } else if (phase.startsWith("TWIST_")) {
    await until("document.querySelector('button[data-unit-id]') || !q('launcher-resume').hidden");
    await evaluate("if (!document.querySelector('button[data-unit-id]')) q('launcher-resume').click()");
    await until("controls.querySelector('button[data-unit-id=\"" + x + "\"]')");
    await evaluate("controls.querySelector('button[data-unit-id=\"" + x + "\"]').click()");
    if (phase === "TWIST_MOVE") {
      await until("!mvnt.hidden && !mvnt.disabled");
      await evaluate("mvnt.click();window.twist=()=>weaponsContent.querySelector('[aria-label=\"Torso twist\"]')");
      await until("twist()?.options.length === 3");
      await evaluate("window.legs=movePreview.facing;twist().value=-1;twist().dispatchEvent(new Event('change'))");
      assert(await evaluate("moveDraft.torsoOffset === -1 && movePreview.facing === legs && movePreview.used === 0"));
      await evaluate("weaponsContent.querySelector('[aria-controls=stand-still-dialog]').click()");
      assert(await evaluate("q('stand-still-message').textContent.includes('torso twist')"));
      await evaluate("q('stand-still-dialog').querySelector('[value=confirm]').click()");
      await until("!sending && (pending || !moveDraft)");
    } else {
      await until("!wpns.hidden && !wpns.disabled");
      await evaluate("wpns.click()");
      await until("mekFireDraft?.facing === " + y);
    }
    console.log(phase + " browser control passed");
  } else if (phase === "PHYSICAL") {
    await until("document.querySelector('button[data-unit-id]') || !q('launcher-resume').hidden");
    await evaluate("if (!document.querySelector('button[data-unit-id]')) q('launcher-resume').click()");
    await until("state?.snapshot?.phase === 'PHYSICAL'");
    await evaluate("controls.querySelector('button[data-unit-id=\"" + x + "\"]').click()");
    await until("!phys.hidden && !phys.disabled");
    await evaluate("phys.click()");
    await evaluate("controls.querySelector('button[data-unit-id=\"" + y + "\"]').click()");
    await until("weaponsContent.querySelector('[data-attack=LIGHT]')");
    await evaluate("weaponsContent.querySelector('[data-attack=LEFT_KICK]').click()");
    await until("weaponsContent.querySelector('input[type=checkbox]')");
    await evaluate("weaponsContent.querySelector('input[type=checkbox]').click()");
    await evaluate("Array.from(weaponsContent.querySelectorAll('button')).find(b => b.textContent === 'Commit attack').click()");
    await until("!state.snapshot.units.find(u => u.id === " + x + ")?.physical || state.snapshot.phase !== 'PHYSICAL'");
    console.log("Physical drawer with illumination passed");
  } else if (phase === "feedback") {
    await until("q('point-blank').open || !q('launcher-resume').hidden");
    await evaluate("if (!q('point-blank').open) q('launcher-resume').click()");
    for (const picks of [[1, 0], [], [1], [0], []]) {
      await until("q('point-blank').open && !q('point-blank').querySelector('input').disabled");
      const token = await evaluate("q('point-blank').dataset.token");
      for (const index of picks) await evaluate("q('point-blank').querySelectorAll('input')[" + index + "].click()");
      const button = picks.length ? "fire" : "decline";
      await evaluate("q('point-blank').querySelector('button[value=" + button + "]').click()");
      await until("!q('point-blank').open || q('point-blank').dataset.token !== '" + token + "'");
    }
    await until("!state.snapshot.decision");
    console.log("All five feedback dialogs passed");
  } else {
    await until("!q('phase-pass').hidden || !q('launcher-resume').hidden");
    await evaluate("if (q('phase-pass').hidden) q('launcher-resume').click()");
    await until("q('phase-pass').offsetWidth && !q('phase-pass').disabled");
    assert.equal(await evaluate("state.snapshot.phase"), phase);
    await evaluate("hexes.get('" + x + "," + y + "').click()");
    await until("q('pre-orders').open");
    assert(await evaluate("q('pre-orders').getBoundingClientRect().right <= innerWidth"));
    await evaluate("q('pre-orders').querySelector('button[value=commit]').click()");
    await until("!q('pre-orders').open && mapDraft.length === 1");
    await evaluate("q('phase-pass').click()");
    await until("q('pre-orders').open");
    await evaluate("q('pre-orders').querySelector('button[value=commit]').click()");
    await until("!state.snapshot.mapOrders || state.snapshot.phase !== '" + phase + "'");
    console.log("Map orders passed", phase);
  }
} finally {
  if (installed) await call("Network.deleteCookies", {name, url});
  await closeTab();
}
