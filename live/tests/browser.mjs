import assert from "node:assert/strict";
import { setTimeout as sleep } from "node:timers/promises";

const [debug, port] = process.argv.slice(2).map(Number);
assert(debug && port, "Expected Chromium debugging port and TTC port");
const cdp = "http://127.0.0.1:" + debug;
const page = await (await fetch(cdp + "/json/new?about:blank", { method: "PUT" })).json();
const socket = new WebSocket(page.webSocketDebuggerUrl);
await new Promise((resolve, reject) => { socket.onopen = resolve; socket.onerror = reject; });
let sequence = 0;
const pending = new Map();
socket.onmessage = ({ data }) => {
  const { id, result, error } = JSON.parse(data);
  if (!pending.has(id)) return;
  pending.get(id)(result, error);
  pending.delete(id);
};
function call(method, params = {}) {
  return new Promise((resolve, reject) => {
    const id = ++sequence;
    pending.set(id, (result, error) => error ? reject(new Error(error.message)) : resolve(result));
    socket.send(JSON.stringify({ id, method, params }));
  });
}
async function evaluate(expression) {
  const reply = await call("Runtime.evaluate", { expression, returnByValue: true });
  assert(!reply.exceptionDetails, reply.exceptionDetails?.exception?.description);
  return reply.result.value;
}
async function until(expression) {
  for (let i = 0; i < 200; i++) {
    if (await evaluate(expression)) return;
    await sleep(100);
  }
  assert.fail(expression);
}
const viewport = (width, height) => call("Emulation.setDeviceMetricsOverride",
  { width, height, deviceScaleFactor: 1, mobile: false });

async function closeTab() {
  socket.close();
  await fetch(cdp + "/json/close/" + page.id);
}
export { call, evaluate, until, viewport, closeTab, port };
