// Run with a disposable Chromium profile against an idle setup instance.
import assert from "node:assert/strict";
import { call, evaluate, until, viewport, closeTab, port } from "./browser.mjs";

try {
  await viewport(390, 844);
  await call("Network.enable");
  await call("Network.setCacheDisabled", {cacheDisabled:true});
  await call("Page.navigate", {url:"http://127.0.0.1:" + port});
  await until("document.querySelector('#startup-continue')?.hidden === false");
  await evaluate(`window.q = id => document.getElementById(id);
    window.editor = key => document.querySelector('[data-trait-editor=' + key + ']');
    window.trait = key => document.querySelector('[data-trait="' + key + '"]');
    q('startup-continue').click();
    for (const value of ['PILOT_SPAS','QUIRKS','EDGE','IMPLANTS']) document.querySelector('#optional-rules [value=' + value + ']').checked = true;
    q('launcher-solo').click();`);
  await until("!q('catalog-filter').disabled");
  await evaluate(`q('catalog-search').value='Phoenix Hawk PXH-1';
    q('catalog-search').dispatchEvent(new Event('input', { bubbles: true }));
    q('catalog-list').querySelector('button').click()`);
  await until("!q('unit-actions').hidden && q('unit-actions').firstChild");
  await evaluate("q('unit-actions').firstChild.click(); q('force-list').querySelector('summary').click()");
  await until("editor('pilot')?.offsetWidth > 0");
  await evaluate("editor('pilot').click()");
  await until("trait('spa:weapon_specialist')");
  assert(await evaluate("q('unit-traits').getBoundingClientRect().right <= innerWidth && q('trait-list').scrollWidth <= q('trait-list').clientWidth"));
  await evaluate(`trait('spa:dodge_maneuver').click();
    const weapon = trait('spa:weapon_specialist');
    weapon.selectedIndex=1;
    weapon.dispatchEvent(new Event('input'));
    q('trait-active').click();`);
  assert(await evaluate("trait('spa:dodge_maneuver') && trait('spa:weapon_specialist') && !trait('edge:edge')"));
  await evaluate("q('trait-active').click();trait('edge:edge').value='3';trait('edge:edge').dispatchEvent(new Event('input'));trait('implant:artificial_pain_shunt').click()");
  await evaluate("q('trait-save').click()");
  await until("editor('pilot').textContent.includes('4 edited')");
  await evaluate("editor('quirks').click()");
  await until("trait('unit:command_mech')");
  assert(await evaluate("trait('unit:command_mech').checked"));
  await evaluate(`trait('unit:command_mech').click();
    q('trait-search').value='Accurate Weapon';
    q('trait-search').dispatchEvent(new Event('input'));
    document.querySelector('[data-trait$=":accurate"]').click(); q('trait-save').click()`);
  await until("editor('quirks').textContent.includes('2 edited')");
  await viewport(1440,900);
  await evaluate("editor('quirks').click()");
  await until("trait('unit:command_mech')");
  assert(await evaluate("!trait('unit:command_mech').checked && document.querySelector('[data-trait$=\":accurate\"]').checked"));
  await evaluate("q('trait-reset').click()");
  assert(await evaluate("trait('unit:command_mech').checked"));
  await evaluate("q('trait-cancel').click()");
  await until("!q('unit-traits').open");
  assert(await evaluate("editor('quirks').textContent.includes('2 edited') && editor('pilot').textContent.includes('4 edited')"));
  console.log("Pilot SPA and quirk editing, filtering, defaults and cancel passed");
} finally {
  await closeTab();
}
