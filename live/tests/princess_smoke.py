"""Offline Solo Practice activation harness. Uses an isolated gateway and a fixed board."""
import json
import os
from pathlib import Path
import socket
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from threading import Thread
import subprocess
import tempfile
import time
import uuid
from urllib.request import Request, urlopen
from urllib.error import HTTPError

runtime = Path(os.environ["MEGAMEK_RUNTIME"]).resolve()
root = Path.cwd()


class FakeGateway(BaseHTTPRequestHandler):
    def log_message(self, *args):
        pass

    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers["content-length"])))
        context = json.loads(body["messages"][1]["content"])
        recap = context["recap"]
        assert recap["friendlyOnMap"] == 1 and recap["enemiesVisible"] == 1, recap
        assert len(json.dumps(recap)) < 1600
        if "intents" in context:
            self.server.commands += 1
            self.reply(dict(nonce=context["nonce"], intent="REGROUP"))
            return
        assert context["intent"] == ("REGROUP" if self.server.mode == "COMMAND" else None)
        self.server.recap_bytes = len(json.dumps(recap, separators=(",", ":")).encode())
        choice = next(c for c in context["candidates"][1:] if (c["x"], c["y"]) !=
                      (context["candidates"][0]["x"], context["candidates"][0]["y"]))
        self.server.choices.append(choice)
        if self.server.mode == "RATE":
            self.send_response(429)
            self.end_headers()
            return
        if self.server.mode == "TIMEOUT":
            time.sleep(1)
            return
        answer = json.dumps(dict(nonce=context["nonce"], candidateId=choice["id"]))
        if self.server.mode == "MALFORMED":
            answer = "not JSON"
        self.reply(answer)

    def reply(self, answer):
        if not isinstance(answer, str):
            answer = json.dumps(answer)
        payload = json.dumps(dict(choices=[dict(message=dict(content=answer))],
                                  usage=dict(prompt_tokens=500, completion_tokens=50))).encode()
        self.send_response(200)
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)


def run(mode, fake, seed):
    failure = mode in {"MISSING", "RATE", "TIMEOUT", "MALFORMED"}
    fake.mode = mode
    fake.commands = 0
    fake.recap_bytes = 0
    with tempfile.TemporaryDirectory() as tmp, socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
        sock.close()
        source = (root / "live/LiveGateway.java").read_text(encoding="utf8")
        source = source.replace("new InetSocketAddress(8080)", f'new InetSocketAddress("127.0.0.1", {port})')
        source = source.replace("var board = boardCatalog.get().takeLayout(layout);",
                                "var board = Board.createEmptyBoard(12, 13);")
        # Set only the native Compute dice source, in the isolated fixture process.
        source = source.replace("game.setupDeployment();", """
            megamek.common.compute.Compute.setRNG(new megamek.common.MMRandom() {
                final java.util.Random dice = new java.util.Random(SEED_VALUE);
                public int randomInt(int max) { return dice.nextInt(max); }
                public float randomFloat() { return dice.nextFloat(); }
            });
            game.setupDeployment();""".replace("SEED_VALUE", str(int(seed)) + "L"))
        if os.getenv("TTC_BFS_TEST_UNITS"):
            source = source.replace("String scenario = System.getenv", 'Configuration.setUnitsDir(new File(System.getenv("TTC_BFS_TEST_UNITS"))); String scenario = System.getenv')
        src = Path(tmp) / "LiveGateway.java"
        src.write_text(source, encoding="utf8")
        log = Path(tmp) / "run.log"

        def call(path, body=None):
            request = Request(f"http://127.0.0.1:{port}/api/{path}",
                              None if body is None else json.dumps(body).encode(),
                              {"Content-Type": "application/json"})
            try:
                with urlopen(request, timeout=10) as response:
                    return json.load(response)
            except HTTPError as err:
                raise AssertionError((path, err.code, err.read()[:250])) from err

        env = {k: v for k, v in os.environ.items() if not k.startswith("TTC_PRINCESS_")}
        env.update(TTC_PRINCESS_ENABLED="true", TTC_PRINCESS_MODEL="fixture",
                   TTC_PRINCESS_ENDPOINT=f"http://127.0.0.1:{fake.server_port}/v1/chat/completions")
        if mode == "MISSING":
            env.pop("TTC_PRINCESS_ENABLED")
        with log.open("w") as output:
            proc = subprocess.Popen(["java", "-Djava.awt.headless=true", "--add-opens",
                "java.base/java.util=ALL-UNNAMED", "--add-opens", "java.base/java.util.concurrent=ALL-UNNAMED",
                "-cp", str(runtime / "lib/*"), str(src), str(root / "live/web"), "meks/3039u/Wolverine WVR-6R.mtf"],
                cwd=runtime, env=dict(env, MEGAMEK_SCENARIO="setup"), stdout=output, stderr=output)
            try:
                for _ in range(240):
                    if proc.poll() is not None:
                        raise RuntimeError("gateway exited")
                    try:
                        units = call("catalog").get("units")
                        if units:
                            break
                    except OSError:
                        pass
                    time.sleep(.25)
                mech = next(u for u in units if u["name"] == "Wolverine WVR-6R")
                order = dict(map=call("maps")["defaultMap"], units=[dict(id=mech["id"], piloting=5, gunnery=4)],
                             bot=dict(mode="ADVANCED" if failure or mode == "COMMAND" else mode, commander=mode == "COMMAND", doctrine="BALANCED", calls=2,
                                      tokens=16000, deadlineMs=250 if mode == "TIMEOUT" else 1500, consent=True))
                if mode == "STANDARD" and os.getenv("TTC_TEST_RAT"):
                    faction = os.environ["TTC_TEST_RAT"]
                    for _ in range(120):
                        rats = call("catalog/rats/3052")
                        if not rats.get("loading"):
                            break
                        time.sleep(.5)
                    assert faction in rats["factions"], rats.get("error")
                    order["opfor"] = dict(faction=faction, year=3052, count=2)
                if mode != "STANDARD":
                    try:
                        call("setup/start", dict(order, bot=dict(order["bot"], consent=False)))
                    except AssertionError as err:
                        assert err.args[0][1] == 400, err
                    else:
                        raise AssertionError("Consent missing")
                call("setup/start", order)
                last = None
                baseline = {}
                activation = None
                started = time.monotonic()
                for _ in range(250):
                    time.sleep(.2)
                    state = call("state")
                    snap = state.get("snapshot")
                    if not snap:
                        continue
                    phase = snap["phase"]
                    gid = state["gameId"]
                    for u in snap["units"]:
                        baseline.setdefault(u["id"], u["armor"])
                    if phase == "MOVEMENT" and activation is None:
                        activation = time.monotonic()
                    if last != (phase, snap.get("turn")):
                        last = phase, snap.get("turn")
                        print(last, state.get("princess"))
                    if phase == "DEPLOYMENT" and snap["deployments"]:
                        if "opfor" in order:
                            assert len(snap["units"]) >= 2, snap["units"]
                        unit = snap["deployments"][0]
                        if unit["zone"]:
                            call("deploy", dict(gameId=gid, id=str(uuid.uuid4()), unit=unit["id"], facing=0,
                                                **unit["zone"][0]))
                    elif phase == "MOVEMENT":
                        for unit in snap["units"]:
                            if unit["movable"]:
                                call("moves", dict(gameId=gid, id=str(uuid.uuid4()), unit=unit["id"],
                                                   x=unit["x"], y=unit["y"], standStill=True))
                    elif phase == "FIRING":
                        if mode == "STANDARD":
                            assert not fake.choices
                        elif failure:
                            stats = state["princess"]
                            assert stats["fallbacks"] == 1 and stats["status"].startswith("Standard fallback"), stats
                            assert stats["calls"] == len(fake.choices) == (0 if mode == "MISSING" else 1), stats
                            assert stats["disagreements"] == 0
                        else:
                            stats = state["princess"]
                            assert fake.commands == int(mode == "COMMAND")
                            assert stats["calls"] == 1 + fake.commands, stats
                            assert len(fake.choices) == stats["disagreements"] == 1, stats
                            assert stats["fallbacks"] == 0, stats
                            bot = next(u for u in snap["units"] if not u["friendly"])
                            match = all(bot[k] == fake.choices[0][k] for k in ("x", "y", "facing"))
                            assert match == (mode in {"ADVANCED", "COMMAND"}), (bot, fake.choices)
                        recap = state["sitrep"]
                        assert recap["friendlyOnMap"] == 1, recap
                        assert recap["enemiesVisible"] == order.get("opfor", {}).get("count", 1), recap
                        assert "intent" not in recap and "REGROUP" not in json.dumps(recap)
                        assert activation is not None
                        print(json.dumps(dict(mode=mode, recapBytes=fake.recap_bytes, scenario="WVR-6R", seed=seed,
                            provider="loopback" if fake.choices else None,
                            model="fixture" if fake.choices else None, outcome="ongoing",
                            objective="reach firing", survival=[u["id"] for u in snap["units"]],
                            armorLost={u["id"]: baseline[u["id"]] - u["armor"] for u in snap["units"]},
                            seconds=time.monotonic()-started, movementSeconds=time.monotonic()-activation,
                            stats=state["princess"])))
                        return
                    elif "REPORT" in phase:
                        call("ready", dict(gameId=gid, report=phase, round=snap["round"]))
                raise AssertionError("Bot did not reach firing")
            except Exception:
                print(log.read_text(errors="replace")[-2200:])
                raise
            finally:
                proc.terminate()
                proc.wait(timeout=10)


if __name__ == "__main__":
    with ThreadingHTTPServer(("127.0.0.1", 0), FakeGateway) as fake:
        Thread(target=fake.serve_forever, daemon=True).start()
        for seed in os.getenv("TTC_TEST_SEEDS", "17,37").split(","):
            for mode in os.getenv("TTC_TEST_MODES", "STANDARD,ADVANCED,SHADOW").split(","):
                fake.choices = []
                run(mode, fake, int(seed))
        fake.shutdown()
