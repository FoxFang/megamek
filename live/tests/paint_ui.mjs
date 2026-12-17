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
    q('startup-continue').click();
    q('launcher-solo').click();`);
  await until("!q('catalog-filter').disabled");
  await evaluate(`q('catalog-search').value='Phoenix Hawk PXH-1';
    q('catalog-search').dispatchEvent(new Event('input', { bubbles: true }));
    q('catalog-list').querySelector('button').click()`);
  await until("!q('unit-actions').hidden && q('unit-actions').firstChild");
  await evaluate("q('unit-actions').firstChild.click(); q('force-list').querySelector('summary').click()");
  await evaluate("q('unit-actions').firstChild.click(); window.paint = i => [...q('force-list').querySelectorAll('li')][i].querySelector('button[aria-haspopup=dialog][title]'); paint(0).click()");
  await until("q('paint-colors').childElementCount && q('paint-patterns').length");
  await evaluate("window.icons = () => [...q('force-list').querySelectorAll('summary img')]; window.defaultUrl=icons()[0].src; q('paint-colors').querySelector('[value=RED]').click()");
  await until("q('paint-preview').src.includes('paint=RED') && q('paint-preview').naturalWidth");
  assert(await evaluate("q('unit-paint').scrollWidth <= q('unit-paint').clientWidth && q('unit-paint').getBoundingClientRect().bottom <= innerHeight"));
  await evaluate("q('paint-all').click()");
  await until("icons().length===2 && icons().every(i=>i.src.includes('paint=RED'))");
  await viewport(1366,768);
  await evaluate("paint(1).click(); q('paint-search').value='clans'; q('paint-search').dispatchEvent(new Event('input')); q('paint-patterns').selectedIndex=0; q('paint-patterns').dispatchEvent(new Event('change')); q('paint-angle').value=45; q('paint-angle').dispatchEvent(new Event('input'))");
  await until("q('paint-preview').src.includes('angle=45') && q('paint-preview').naturalWidth");
  await evaluate("q('paint-save').click()");
  assert(await evaluate("icons()[1].src.includes('angle=45') && icons()[0].src.includes('paint=RED')"));
  const urls = await evaluate("[defaultUrl,...icons().map(i=>i.src)]");
  const bytes = await Promise.all(urls.map(async url=>Buffer.from(await (await fetch(url)).arrayBuffer())));
  assert.equal(new Set(bytes.map(b=>b.toString('base64'))).size,3);
  await evaluate("paint(1).click();q('paint-reset').click();q('paint-cancel').click()");
  assert(await evaluate("icons()[1].src.includes('angle=45')"));
  await evaluate("paint(1).click();q('paint-reset').click();q('paint-save').click()");
  assert(await evaluate("icons()[1].src===defaultUrl"));
  console.log("Paint preview, force, individual, cancel and reset passed.");
} finally { await closeTab(); }
