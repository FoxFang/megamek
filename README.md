# TTC Simulator - Local playtest guide

**TTC Simulator is an independent fork of the [original MegaMek project](https://github.com/MegaMek/megamek).** Clan Fox maintains this playtest branch separately from the upstream MegaMek team.

Thanks to the original MegaMek development team and contributors. The splash artwork is an AI-assisted adaptation of Alex Iglesias's original Balgaire reference illustration. See the included MegaMek license files and the font license under live/web/assets/lobby/.

This runs the browser client, TTC middleware and headless MegaMek together on your computer. You can play against Princess or host a match in separate browser profiles. You don't need a production account, VPS access, a local JDK or an LLM. This single-container setup doesn't reproduce the public server's isolated practice pool.

## First launch

Install Git, Python 3.12 or newer, curl and Docker with the Compose v2 plugin. Start Docker Desktop in Linux container mode on Windows or macOS. Check `docker compose version` and `docker info`. Allow several GB of free disk space and a few minutes for downloads and Java compilation.

Run these commands in PowerShell or a terminal. On Linux or macOS use `python3` if that is your Python 3 command.

```sh
git clone --single-branch --branch ttc-playtest https://github.com/FoxFang/megamek.git ttc-playtest
cd ttc-playtest
git rev-parse HEAD
python deploy/playtest.py
```

Open [TTC Simulator](http://127.0.0.1:8081/) after the ready message. The first run fetches about 584 MB of release data plus engine source and Docker layers. Java deprecation warnings are expected. The script verifies the release archive and builds the fork inside the container. It caches downloads under runtime/. The helper runs the game locally.

If port 8081 is in use, run `python deploy/playtest.py --port 8161` and open [port 8161](http://127.0.0.1:8161/). Use the same flag on each rebuild. Start with a browser tab to rule out a stale installed PWA.

## A useful first test

1. Tap through startup, listen for the menu music, then try disabling it in Settings.
2. Choose Solo Practice, select a map format, choose a board and open the preview. Search for Balgaire or Wolverine, add a unit and configure the opposing force. Deploy, move and fire.
3. For multiplayer, choose New Game, create a match and copy the invitation. Join from a second browser profile on the same machine. Tabs in the same profile share cookies. Try refreshing and reconnecting during a turn.
4. On touch devices, note the browser, operating system, orientation and whether you used a tab or a home-screen app. The local port listens on loopback only. For a tester on another computer, use an SSH tunnel such as `ssh -N -L 8081:127.0.0.1:8081 user@docker-host`. Open the forwarded address locally. A localhost invite on another machine otherwise points to that machine.

## Stop, update and troubleshoot

Run commands from the companion repository. Stopping preserves the named saves and logs volumes. Close an active match before changing versions.

```sh
docker compose -f compose.playtest.yml ps
docker compose -f compose.playtest.yml logs --tail 100 live
docker compose -f compose.playtest.yml stop
docker compose -f compose.playtest.yml start
```

To update, save any edits first, then run `git pull --ff-only origin ttc-playtest` and `python deploy/playtest.py` again. To remove the container and network while keeping your data, run `docker compose -f compose.playtest.yml down`. Adding `-v` also deletes all playtest saves and logs. Back up anything you need first.

- **Docker isn't reachable**. Start Docker and verify Linux containers are enabled. If compilation is killed for memory, increase Docker's available memory.
- **Download or clone fails**. Check access to GitHub and Docker Hub. A checksum error means the cached archive is unusable. Move only the reported archive aside and retry.
- **Startup takes too long**. Check the logs and retry the status command. The initial board and unit scans take time. Visit [/api/state](http://127.0.0.1:8081/api/state) and [/api/maps](http://127.0.0.1:8081/api/maps) on the selected port. A fresh server should report setup and eventually return a board list.
- **Unexpected old game**. The saves volume survives rebuilds. Finish or close the existing lobby first. Use a separate browser profile when checking session behavior.

## Java contributors

The [engine branch](https://github.com/FoxFang/megamek/tree/ttc-beta-gold) is pinned at `6a0c2a818cc15f594989fff06c446884fb2026f3`. Stock MegaMek 0.51.02.1 supplies data and dependency libraries. The Docker build removes its stock library JAR and compiles the fork with Java 21. This creates a headless test runtime, not a desktop distribution.

- Start with `live/LiveGateway.java` for the API, match state and game integration, `live/web/` for browser behavior, and `live/tests/` for existing regressions. Re-run the helper after changing gateway or browser source.
- For engine changes, use a separate checkout of the engine branch. Running `python deploy/playtest.py --prepare-only` prepares both build inputs. To test a committed engine change, run `git -C ../megamek archive --format=tar --output=../ttc-playtest/runtime/playtest/engine.tar HEAD megamek/src megamek/resources` with those sibling directory names. Then run `docker compose -f compose.playtest.yml up -d --build --wait --wait-timeout 300`. The Python helper restores the pinned source on its next run.
- Send small changes as pull requests targeting the ttc-playtest branch of FoxFang/megamek. Identify any paired engine commit explicitly. Include a regression test or a short reproducible scenario.

## Report a bug

Include the companion commit from `git rev-parse HEAD`, any custom engine commit, OS, browser and version, input device, game mode, rules, map, units, phase, and the shortest steps to reproduce. Describe expected and observed behavior and whether a refresh helped. Attach a cropped screenshot or relevant log excerpt. Remove invitation codes, cookies, personal details, keys and private server addresses.
