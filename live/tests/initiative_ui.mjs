// Run via TTC_NETWORK_UI_DEBUG in the c3i and nova hosted tests with a disposable browser profile.
import assert from "node:assert/strict";
import { call, evaluate, until, viewport, closeTab, port } from "./browser.mjs";

const url = "http://127.0.0.1:" + port;
const [id, network] = process.argv.slice(4).map(Number);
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
  await viewport(network === 2 ? 1440 : 390, network === 2 ? 900 : 844);
  await call("Page.navigate", {url});
  await until("document.querySelector('#startup-continue')?.hidden === false");
  await evaluate("window.q = id => document.getElementById(id); q('startup-continue').click()");
  await until("q('results').open || !q('launcher-resume').hidden");
  await evaluate("if (!q('results').open) q('launcher-resume').click()");
  await until("q('results').open && q('initiative-networks').children.length === 2");
  await evaluate("Array.from(q('initiative-networks').children).find(b => b.textContent.endsWith(' #" + id + "')).click()");
  await until("q('status-advanced').open && q('status-network')");
  assert(await evaluate("q('status-network').getBoundingClientRect().right <= innerWidth"));
  await evaluate("q('status-network').value=" + network + "; q('status-network').dispatchEvent(new Event('change'))");
  await until("!equipmentSending && q('status-network')?.value === '" + network + "' && !equipmentView.error");
  assert(await evaluate("q('status-advanced').textContent.includes('Network " + network + "')"));
  await evaluate("q('status-advanced').close()");
  assert(await evaluate("q('results').open"));
  console.log("Initiative to Advanced Status network", network, "passed");
} finally {
  if (installed) await call("Network.deleteCookies", {name, url});
  await closeTab();
}
