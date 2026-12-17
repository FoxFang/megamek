// Node 22+ against a disposable Chromium profile with remote debugging enabled.
// node live/tests/lobby_ui.mjs <debug-port> <idle TTC port with Clan Fox installed>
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
  assert(await evaluate("q('catalog-list').childElementCount < 50"));
  await evaluate("if (q('art-mode').ariaPressed !== 'true') q('art-mode').click(); pick('Balgaire Primary'); pick('Red Hunter Primary')");
  await until("document.querySelector('.illustration')?.src.endsWith('/red-hunter.webp')");
  await evaluate("q('art-mode').click()");
  await call("Page.reload");
  await until("typeof window.q === 'undefined'");
  await enter();
  assert.equal(await evaluate("q('art-mode').ariaPressed"), "false");
  await viewport(390, 844);
  await call("Network.setBlockedURLs", { urls: ["*/assets/inari/Balgaire.png*"] });
  await evaluate("pick('Balgaire Primary'); q('art-mode').click()");
  await until("document.querySelector('.sprite')?.naturalWidth > 0 && !q('unit-actions').hidden");
  await sleep(450);
  assert(await evaluate("!document.querySelector('.illustration') && q('unit-view').offsetWidth > 0"));
  await evaluate("q('unit-actions').firstChild.click(); q('unit-actions').firstChild.click()");
  await until("q('assigned-count').textContent === '2' && !q('force-bv').textContent.includes('Updating')");
  assert(await evaluate("q('force-drop').offsetWidth > 0 && document.body.scrollWidth <= innerWidth"));
  await evaluate("q('force-list').querySelector('li>button').click(); q('lobby-tabs').firstElementChild.click()");
  assert.equal(await evaluate("q('assigned-count').textContent"), "1");
  await evaluate("q('catalog-filter').click(); q('catalog-filter-form').elements.maxTons.value=89; q('catalog-filter-form').requestSubmit()");
  assert(await evaluate("!q('catalog-list').querySelector('button') && q('unit-actions').hidden"));
  await evaluate("q('catalog-filter').click(); q('filter-clear').click()");
  assert.equal(await evaluate("q('catalog-search').value"), "Balgaire Primary");
  await viewport(768, 1024);
  await call("Network.setBlockedURLs", { urls: ["*/catalog-sprite/*"] });
  await evaluate("pick('Wolverine WVR-6R')");
  await until("document.querySelector('.scope .unavailable') && !q('unit-actions').hidden");
  await viewport(1024, 768);
  await until("[...document.querySelectorAll('.setup-columns > section')].every(p => p.offsetWidth > 0)");
  console.log("Lobby artwork, fallback, roster, filters and responsive layout passed");
} finally {
  await closeTab();
}
