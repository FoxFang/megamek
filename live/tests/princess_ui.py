"""Exercise the real setup form offline with Chromium and an isolated browser profile."""
import json
import os
from urllib.request import Request, urlopen
import threading
from pathlib import Path
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import subprocess
import tempfile

web = Path(__file__).resolve().parents[1] / "web"
html = (web / "index.html").read_text(encoding="utf8")
section = html[html.index('<section id="setup"'):html.index('<section id="launcher-result"')]
hud = html[html.index('<button id="sitrep-hud"'):html.index('<button id="review-phase"')]
hud += html[html.index('<dialog id="sitrep"'):html.index('<dialog id="radar"')]
app = (web / "app.js").read_text(encoding="utf8")
recap = app[app.index("const sitrep = document.querySelector"):app.index("function render() {")]
setup = "\n".join((web / name).read_text(encoding="utf8") for name in ("lobby.js", "setup.js"))
setup = setup.replace("  const roster = [];", '  const roster = [{id: 1, type: "Mek", bv: 100}];')
test = """
const get = id => document.getElementById(id);
const mode = get("princess-mode"), consent = get("princess-consent");
const start = get("setup-start"), limit = get("princess-calls");
function input(node, value) {
    node.value = value;
    node.dispatchEvent(new Event("input", {bubbles: true}));
}
function check(value, message) { if (!value) throw Error(message); }
(async () => { try {
    check(mode.value === "RANGE" && !consent.checked, "range default");
    input(mode, "STANDARD");
    check(get("princess-options").hidden && !start.disabled, "standard needs no config");
    input(get("opfor-source"), "faction");
    await new Promise(resolve => {
        const updates = new MutationObserver(() => { updates.disconnect(); resolve(); });
        updates.observe(get("opfor-choice"), {childList:true});
    });
    check(get("opfor-choice").value === "FS" && !start.disabled, "faction loaded");
    input(get("opfor-source"), "table");
    input(get("opfor-filter"), "Fox");
    check(get("opfor-choice").value === "Clan Fox - BattleMeks", "Clan Fox table");
    input(get("opfor-count"), "13");
    check(start.disabled, "reject oversized force");
    input(get("opfor-count"), "5");
    input(mode, "ADVANCED");
    check(!get("princess-options").hidden && start.disabled, "consent required");
    consent.click();
    check(!start.disabled, "enable advanced");
    input(limit, "101");
    consent.click();
    check(start.disabled, "reject over budget");
    input(limit, "3");
    check(!consent.checked, "reset consent");
    input(mode, "SHADOW");
    get("princess-commander").click();
    consent.click();
    start.click();
    check(sent.opfor.table === "Clan Fox - BattleMeks" && sent.opfor.count === 5, "RAT submission");
    check(sent.bot.mode === "SHADOW" && sent.bot.calls === 3 && sent.bot.commander && sent.bot.consent, "submit");
    check(!consent.checked && !JSON.stringify(sent).includes("endpoint"), "no persisted consent or endpoint");
    state = {sitrep: { round: 2, friendlyOnMap: 1, enemiesVisible: 0, contactsLost: 1,
        trends: [], enemy: [], friendly: ["F1 at 0505"], events: [], lastKnown: ["E2 last seen 0303 R1"] }};
    renderSitrep();
    get("sitrep-hud").click();
    check(get("sitrep").open && get("sitrep-body").textContent.includes("0303"), "last known position");
    state.sitrep.lastKnown = [];
    state.sitrep.contactsLost = 0;
    renderSitrep();
    check(!get("sitrep-body").textContent.includes("0303"), "live refresh");
    state = {};
    renderSitrep();
    check(get("sitrep-hud").hidden && !get("sitrep").open, "clear on reset");
    document.title = "PASS";
} catch (e) { document.title = e.message; } })();
"""
with tempfile.TemporaryDirectory() as tmp:
    page = Path(tmp) / "test.html"
    page.write_text('<!doctype html><title>FAIL</title>' + hud + section + """
    <script>
    window.ttcMaps = {picker: () => ({layout: () => ({})})};
    window.ttcLauncher = {preferences: {totalWarfare:false}};
    let sent, state;
    window.fetch = async (url, args) => {
        if (url === "/api/catalog/rats/3052") return {ok:true, json:async()=>({
            tables:["Clan Fox - BattleMeks", "Stock"], factions:{FS:"Federated Suns"}
        })};
        sent = JSON.parse(args.body);
        return {ok:true, json:async()=>({})};
    };
    </script><script>""" + setup + "</script><script>" + recap + "</script><script>" + test + "</script>", encoding="utf8")
    chrome = os.environ.get("CHROME", r"C:\Program Files\Google\Chrome\Application\chrome.exe")
    done = threading.Event()
    class Fixture(BaseHTTPRequestHandler):
        def log_message(self, *args):
            pass

        def do_GET(self):
            print("UI fixture", self.path)
            if self.path.startswith("/result/"):
                self.server.result = self.path
                done.set()
                self.send_response(204)
                self.end_headers()
                return
            self.send_response(200)
            self.send_header("Content-Type", "text/html; charset=utf-8")
            self.end_headers()
            self.wfile.write(page.read_bytes() + b'<script>const report = new XMLHttpRequest(); report.open("GET", "/result/"+encodeURIComponent(document.title), false); report.send()</script>')

    with ThreadingHTTPServer(("127.0.0.1", 0), Fixture) as server:
        server.result = None
        server.timeout = 5
        threading.Thread(target=server.serve_forever, daemon=True).start()
        url = f"http://127.0.0.1:{server.server_port}/"
        if debug := os.getenv("CHROMIUM_DEBUG_PORT"):
            # Reuse an isolated browser when the installed launcher exits without navigating.
            base = f"http://127.0.0.1:{int(debug)}/json/"
            with urlopen(Request(base + "new?" + url, method="PUT"), timeout=10) as response:
                tab = json.load(response)["id"]
            try:
                done.wait(12)
            finally:
                urlopen(base + "close/" + tab, timeout=10).close()
        else:
            proc = subprocess.Popen([chrome, "--headless=new", "--disable-gpu", "--disable-background-networking",
                                     "--no-first-run", "--user-data-dir=" + str(Path(tmp) / "profile"),
                                     "--dump-dom", url], stdout=subprocess.DEVNULL)
            done.wait(12)
            proc.wait(timeout=10)
        server.shutdown()
        assert server.result == "/result/PASS", server.result
    print("Princess setup, consent, budget and Shadow submission passed")
