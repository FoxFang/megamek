// Node 22+ against a disposable Chromium profile with remote debugging enabled.
// node live/tests/network_ui.mjs <debug-port> <idle TTC port with Clan Fox installed>
import { setTimeout as sleep } from "node:timers/promises";
import assert from "node:assert/strict";
import { call, evaluate, until, viewport, closeTab, port } from "./browser.mjs";

async function enter() {
  await until("document.querySelector('#startup-continue')?.hidden === false");
  await evaluate(`window.q = id => document.getElementById(id);
    window.input = (id, text) => {
      q(id).value = text;
      q(id).dispatchEvent(new Event("input", { bubbles: true }));
    };
    window.pick = text => {
      input("catalog-search", text);
      q("catalog-list").querySelector("button").click();
    };
    q("startup-continue").click();
    q("launcher-solo").click()`);
  await until("!q('catalog-filter').disabled");
}
try {
  await viewport(1440, 900);
  await call("Network.enable");
  await call("Network.setCacheDisabled", { cacheDisabled: true });
  await call("Page.navigate", { url: "http://127.0.0.1:" + port });
  await enter();
  await evaluate("pick('Preta C-PRT-O Invictus')");
  await until("q('unit-actions').firstChild && !q('unit-actions').hidden");
  await evaluate("q('unit-actions').firstChild.click(); q('unit-actions').firstChild.click()");
  await until("q('assigned-count').textContent === '2' && !q('force-bv').textContent.includes('Updating')");
  const base = await evaluate("q('force-bv').textContent");
  await evaluate(`window.links = [...q('force-list').querySelectorAll('select')].filter(s => s.parentElement.textContent.includes('C3i'));
    for (const s of links) { s.value = 1; s.dispatchEvent(new Event('change')); }`);
  assert.equal(await evaluate("links.length"), 2);
  await until("!q('force-bv').textContent.includes('Updating')");
  assert.notEqual(await evaluate("q('force-bv').textContent"), base);
  await evaluate("links[1].value = 0; links[1].dispatchEvent(new Event('change'))");
  await until("!q('force-bv').textContent.includes('Updating')");
  assert.equal(await evaluate("q('force-bv').textContent"), base);
  await viewport(390, 844);
  await evaluate("q('force-list').querySelector('summary').click()");
  await sleep(250);
  assert(await evaluate("document.body.scrollWidth <= innerWidth"));
  console.log("C3i roster link, unlink, BV refresh and narrow layout passed");
} finally { await closeTab(); }
