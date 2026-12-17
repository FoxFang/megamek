"""Exercise lateral previews and commit on an isolated clear board. Requires the Clan Fox pack."""
import json
import os
from pathlib import Path
import socket
import subprocess
import tempfile
import time
from urllib.request import Request, urlopen
from urllib.error import HTTPError
import uuid

live = Path(__file__).resolve().parents[1]
runtime = Path(os.environ["MEGAMEK_RUNTIME"]).resolve()


def call(path, data=None, reject=False):
    request = Request(f"http://127.0.0.1:{port}/api/{path}",
                      None if data is None else json.dumps(data).encode(), {"Content-Type": "application/json"})
    try:
        with urlopen(request, timeout=15) as response:
            result = json.load(response)
    except HTTPError as error:
        message = error.read().decode()
        if path == "state" and error.code == 503 and "Waiting for the MegaMek player" in message:
            return {}
        if reject and error.code in (400, 409):
            return message
        raise AssertionError((path, data, error.code, message)) from error
    assert not reject, result
    return result


def exercise():
    for _ in range(320):
        try:
            catalog = call("catalog").get("units")
            if catalog:
                break
        except OSError:
            pass
        time.sleep(.25)
    else:
        raise AssertionError("Catalog unavailable")
    roster = [dict(id=next(u["id"] for u in catalog if u["name"] == name), piloting=5, gunnery=4)
              for name in ("Balgaire Primary", "Wolverine WVR-6R")]
    call("setup/start", dict(map=call("maps")["defaultMap"], units=roster))
    committed = False
    last = None
    for _ in range(180):
        time.sleep(.2)
        state = call("state")
        snap = state.get("snapshot")
        if not snap:
            continue
        gid = state["gameId"]
        phase = snap["phase"]
        if phase != last:
            print(phase, flush=True)
            last = phase
        if phase == "DEPLOYMENT" and snap["deployments"]:
            deployment = snap["deployments"][0]
            zone = deployment["zone"]
            if zone:
                cell = next(c for c in zone if c["x"] == (4 if deployment["id"] == 1 else 8) and c["y"] == 11)
                call("deploy", dict(gameId=gid, id=str(uuid.uuid4()), unit=deployment["id"], facing=0, **cell))
        elif "REPORT" in phase:
            call("ready", dict(gameId=gid, report=phase, round=snap["round"]))
        elif phase == "MOVEMENT":
            units = {u["id"]: u for u in snap["units"]}
            quad = units[1]
            if committed:
                if (quad["x"], quad["y"]) == (5, 10):
                    assert quad["facing"] == 0, quad
                    print("Quad shifted and kept its facing after commit")
                    return
                continue
            if not quad["movable"]:
                continue
            assert quad["movement"]["lateral"] and not units[2]["movement"]["lateral"]
            def order(x, y, unit=1):
                return dict(gameId=gid, unit=unit, mode="LATERAL", x=x, y=y, route=[dict(x=x, y=y)])
            assert "quad" in call("move-preview", order(9, 10, 2), reject=True).lower()
            for x in (3, 5):
                for y in (10, 11):
                    step = order(x, y)
                    preview = call("move-preview", step)
                    assert preview["canCommit"] and preview["facing"] == 0 and preview["used"] == 2, preview
                    assert preview["route"] == step["route"], preview
            move = order(5, 10)
            turned = call("move-preview", dict(move, facing=1))
            assert turned["facing"] == 1 and turned["used"] == 3, turned
            multi = call("move-preview", dict(move, x=6, route=move["route"] + [dict(x=6, y=10)]))
            assert multi["used"] == 4 and multi["facing"] == 0, multi
            assert multi["movementType"] == "MOVE_RUN", multi
            call("move-preview", dict(move, x=6, y=12, route=[dict(x=5, y=11), dict(x=6, y=12)]), reject=True)
            call("move-preview", order(6, 10), reject=True)
            walked = call("move-preview", dict(move, mode="WALK"))
            assert walked["facing"] == 1, walked
            call("moves", dict(move, id=str(uuid.uuid4())))
            committed = True
    raise AssertionError(("Move never completed", last, committed))


with tempfile.TemporaryDirectory() as folder:
    with socket.socket() as sock:
        sock.bind(("127.0.0.1", 0))
        port = sock.getsockname()[1]
    source = (live / "LiveGateway.java").read_text(encoding="utf8")
    source = source.replace("new InetSocketAddress(8080)", f'new InetSocketAddress("127.0.0.1", {port})')
    source = source.replace("var board = boardCatalog.get().takeLayout(layout);",
                            "var board = Board.createEmptyBoard(12, 13);")
    if os.getenv("TTC_BFS_TEST_UNITS"):
        source = source.replace("String scenario = System.getenv",
                                'Configuration.setUnitsDir(new File(System.getenv("TTC_BFS_TEST_UNITS"))); String scenario = System.getenv')
    src = Path(folder) / "LiveGateway.java"
    src.write_text(source, encoding="utf8")
    with (Path(folder) / "run.log").open("w") as output:
        proc = subprocess.Popen(["java", "-Djava.awt.headless=true", "--add-opens",
            "java.base/java.util=ALL-UNNAMED", "--add-opens", "java.base/java.util.concurrent=ALL-UNNAMED",
            "-cp", str(runtime / "lib/*"), str(src), str(live / "web"), "meks/3039u/Wolverine WVR-6R.mtf"],
            cwd=runtime, env=dict(os.environ, MEGAMEK_SCENARIO="setup"), stdout=output, stderr=output)
        try:
            exercise()
        finally:
            proc.terminate()
            proc.wait(timeout=10)
