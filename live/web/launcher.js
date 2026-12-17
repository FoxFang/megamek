(() => {
  const home = document.querySelector("#launcher");
  const setup = document.querySelector("#setup");
  const game = document.querySelector("main");
  const result = document.querySelector("#launcher-result");
  const settings = document.querySelector("#launcher-settings");
  const connect = document.querySelector("#launcher-connect");
  const remote = document.querySelector("#launcher-remote");
  const back = document.querySelector("#launcher-back");
  const newGame = document.querySelector("#launcher-new");
  const solo = document.querySelector("#launcher-solo");
  const endPractice = document.querySelector("#practice-end");
  let practiceNote = "";
  let practiceIdle = 0;
  const join = document.querySelector("#launcher-join");
  const hostPanel = document.querySelector("#launcher-host");
  const joinPanel = document.querySelector("#launcher-join-panel");
  const match = document.querySelector("#launcher-match");
  const hostForm = document.querySelector("#match-host-form");
  const { doubleBlind, tacticalSensors } = hostForm.elements;
  function syncSensorSetting() {
    tacticalSensors.disabled = !doubleBlind.checked;
  }
  doubleBlind.addEventListener("change", syncSensorSetting);
  syncSensorSetting();
  const hostMaps = window.ttcMaps.picker("#host-map-picker", () => {
    const ready = Boolean(hostMaps.layout());
    hostForm.querySelector("button[type=submit]").disabled = !ready;
    document.querySelector("#host-hint").textContent = ready
      ? "Create the match to get an invite code." : "Select a map to create your match.";
  });
  const joinForm = document.querySelector("#match-join-form");
  const matchRules = document.querySelector("#match-rules");
  const matchInvite = document.querySelector("#match-invite");
  const matchLink = document.querySelector("#match-link");
  const matchCopy = document.querySelector("#match-copy");
  const matchPlayers = document.querySelector("#match-players");
  const matchEdit = document.querySelector("#match-edit");
  const matchStart = document.querySelector("#match-start");
  const matchPlay = document.querySelector("#match-play");
  const matchLeave = document.querySelector("#match-leave");
  const matchStatus = document.querySelector("#match-status");
  const matchError = document.querySelector("#match-error");
  const initialInvite = new URLSearchParams(location.search).get("match")?.trim().toUpperCase();
  if (initialInvite) joinForm.elements.code.value = initialInvite;
  let inviteHandled = false;
  let matchBusy = false;
  let awaitingMatch = false;
  let copiedInvite = false;

  const resume = document.querySelector("#launcher-resume");
  const connectOpen = document.querySelector("#launcher-connect-open");
  const settingsOpen = document.querySelector("#launcher-settings-open");
  const homeStatus = document.querySelector("#launcher-status");
  const connectForm = document.querySelector("#launcher-server-form");
  const connectStatus = document.querySelector("#launcher-connect-status");
  const remoteStatus = document.querySelector("#launcher-remote-status");
  const playerList = document.querySelector("#launcher-players");
  const disconnect = document.querySelector("#launcher-disconnect");
  const viewGame = document.querySelector("#launcher-view-game");
  const music = document.querySelector("#menu-music");
  const musicEnabled = document.querySelector("#settings-music");
  const splash = document.querySelector("#startup-splash");
  const labels = document.querySelector("#settings-labels");
  const edgeSlide = document.querySelector("#settings-edge");
  const optionalRules = document.querySelector("#optional-rules");
  const ruleFields = [...optionalRules.querySelectorAll("input[type=checkbox][value]")];
  document.querySelector("#optional-rules-open").addEventListener("click", () => optionalRules.showModal());
  const victoryFields = [...document.querySelectorAll("#victory-settings input")];
  function victorySettings() {
    const values = Object.fromEntries(victoryFields.map(input => [input.name, input.type === "checkbox" ? input.checked : input.valueAsNumber]));
    return values.rounds || values.destroyed || values.ratio || values.kills || values.commanders ? values : null;
  }
  function victorySummary(v) {
    if (!v) return "";
    return " | " + [v.rounds && v.rounds + " rounds", v.destroyed && v.destroyed + "% BV destroyed",
      v.ratio && v.ratio + "% BV ratio", v.kills && v.kills + " kills", v.commanders && "Eliminate commanders (first in roster)",
      (v.destroyed || v.ratio || v.kills || v.commanders) && v.required + " required"].filter(Boolean).join(", ");
  }
  const environment = document.querySelector("#planet-settings");
  const conditions = environment.querySelector("fieldset");
  const custom = environment.querySelector("input[type=checkbox]");
  const fields = [...conditions.querySelectorAll("[name]")];
  function syncConditions() {
    conditions.disabled = !custom.checked;
    const control = Object.fromEntries(fields.map(field => [field.name, field]));
    const vacuum = control.atmosphere.value === "VACUUM";
    const thin = vacuum || ["TRACE", "THIN"].includes(control.atmosphere.value);
    control.weather.disabled = control.fog.disabled = thin;
    if (thin) { control.weather.value = "CLEAR"; control.fog.value = "FOG_NONE"; }
    const wind = vacuum ? "CALM" : ({ GUSTING_RAIN: "STRONG_GALE", SNOW_FLURRIES: "MOD_GALE",
      ICE_STORM: "MOD_GALE", LIGHTNING_STORM: "MOD_GALE" })[control.weather.value];
    control.wind.disabled = !!wind;
    if (wind) control.wind.value = wind;
    control.direction.disabled = vacuum;
  }
  optionalRules.addEventListener("change", () => { syncConditions(); saveSettings(); });
  const calledShots = document.querySelector("#settings-called-shots");
  const totalWarfare = document.querySelector("#settings-total-warfare");
  const phase = document.querySelector("#phase");
  const turn = document.querySelector("#turn");
  const screens = { home, setup, game, result, settings, connect, remote, host: hostPanel, join: joinPanel, match };
  const settingsKey = "ttc-simulator.preferences";
  let current = "home";
  const backgrounds = ["Balgaire", "Rabid-Fox", "Red-Hunter", "Shadow-Fox"];
  let lastScene;
  function chooseArt(panel) {
    const choices = backgrounds.filter(name => name !== panel.dataset.art && name !== lastScene);
    const art = choices[Math.floor(Math.random() * choices.length)];
    lastScene = art;
    panel.dataset.art = art;
    panel.style.setProperty("--scene", "url(/assets/inari/" + art + ".png)");
  }
  chooseArt(home);
  let latest;
  let connected = false;
  let connecting = false;
  let awaitRemoteBoard = false;

  try {
    const saved = JSON.parse(localStorage.getItem(settingsKey) ?? "{}");
    if (["auto", "always", "off"].includes(saved.labels)) labels.value = saved.labels;
    if (typeof saved.edgeSlide === "boolean") edgeSlide.checked = saved.edgeSlide;
    for (const field of ruleFields) field.checked = saved.optionalRules?.includes(field.value) ?? false;
    for (const input of victoryFields) {
      const value = saved.victoryRules?.[input.name];
      if (input.type === "checkbox") input.checked = !!value;
      else if (value != null) input.value = value;
    }
    custom.checked = !!saved.environment;
    for (const field of fields) if (saved.environment?.[field.name] != null) field.value = saved.environment[field.name];
    syncConditions();
    calledShots.checked = saved.calledShots === true;
    totalWarfare.checked = saved.totalWarfare === true;
    musicEnabled.checked = saved.music !== false;
    window.ttcLobby.setArt(saved.autoArt !== false);
  } catch {
    // Session defaults are still usable when storage is unavailable.
  }

  function preferences() {
    const environment = custom.checked ? Object.fromEntries(fields.map(field =>
      [field.name, field.type === "number" ? field.valueAsNumber : field.value])) : null;
    return { environment, victoryRules: victorySettings(), optionalRules: ruleFields.filter(field => field.checked).map(field => field.value), calledShots: calledShots.checked, labels: labels.value, edgeSlide: edgeSlide.checked, totalWarfare: totalWarfare.checked,
      music: musicEnabled.checked, autoArt: window.ttcLobby.autoArt() };
  }

  function saveSettings() {
    try {
      localStorage.setItem(settingsKey, JSON.stringify(preferences()));
    } catch {
      // The controls still apply to the current browser session.
    }
  }

  function syncMusic() {
    if (!musicEnabled.checked || (splash.inert && current !== "home" && current !== "settings")) {
      music.pause();
    } else if (music.paused) {
      // Browsers may require the user's splash click before allowing playback.
      music.play().catch(error => {
        if (!["NotAllowedError", "AbortError"].includes(error.name)) console.warn("Menu music unavailable", error);
      });
    }
  }

  splash.addEventListener("click", syncMusic);
  musicEnabled.addEventListener("change", () => {
    saveSettings();
    syncMusic();
  });
  syncMusic();

  function show(screen) {
    if (current === screen) return;
    current = screen;
    document.querySelector("#live-app > header span.lobby-only").textContent =
      { connect: "Server connection", remote: "Server lobby", join: "Join game", result: "After action report" }[screen]
      ?? "Pregame lobby";
    syncMusic();
    if (screen === "home" || screen === "settings") chooseArt(screens[screen]);
    renderLauncher();
    const heading = screens[screen].querySelector("h2");
    if (heading) {
      heading.tabIndex = -1;
      heading.focus({ preventScroll: true });
    }
  }

  function renderLauncher() {
    const room = latest?.room;
    const active = Boolean(latest?.victory || latest?.snapshot || latest?.remoteWaiting || room);
    const onServer = Boolean(latest?.remoteAddress || connected);
    for (const [name, section] of Object.entries(screens)) {
      if (name !== "setup") section.hidden = name !== current;
    }
    window.showPregame(current === "setup" && Boolean(latest?.setup || room && !room.started && !room.ready));
    back.hidden = current === "home" || current === "result";
    resume.hidden = !active;
    resume.querySelector("span").textContent = latest?.victory ? "View Match Result"
      : room && !latest.snapshot ? "Return to Lobby" : onServer ? "Return to Server" : "Resume Game";
    newGame.disabled = !latest?.setup || Boolean(room);
    join.disabled = !latest?.setup || Boolean(room);
    solo.hidden = Boolean(latest?.invitesOnly && !practiceIdle);
    endPractice.hidden = !latest?.practiceActive || Boolean(latest?.victory);
    if (latest?.practiceActive) solo.hidden = true;
    solo.disabled = !latest?.setup || Boolean(room) || connecting || connected;
    connectOpen.hidden = Boolean(latest?.invitesOnly);
    connectOpen.disabled = Boolean(room) || (!latest?.setup && !onServer) || connecting;
    homeStatus.textContent = latest?.practiceActive ? "Private practice. Ends after " + Math.ceil(practiceIdle / 60) + " minutes without input."
      : practiceNote && !active ? practiceNote : room ? "Match " + room.code
      : active ? onServer ? "Server session: " + (latest.remoteAddress ?? "Connecting") : "A local match is running." : "";
    if (room && current === "match") renderMatch(room);
    if (current === "result") window.ttcVictory.render(latest);
    disconnect.hidden = !onServer;
    viewGame.hidden = !latest?.snapshot && !latest?.victory;
    viewGame.textContent = latest?.victory ? "View Match Result" : "View game";
    if (current !== "game") {
      phase.textContent = current === "setup" ? "Pregame" : "";
      turn.textContent = "";
    }
    if (current === "remote") {
      const names = latest?.players ?? [];
      if (playerList.dataset.names !== JSON.stringify(names)) {
        playerList.dataset.names = JSON.stringify(names);
        playerList.replaceChildren(...names.map(name => {
          const item = document.createElement("li");
          item.textContent = name;
          return item;
        }));
      }
      remoteStatus.textContent = latest?.victory ? "Match complete." : latest?.remoteWaiting
        ? latest.connected ? "Connected as " + latest.player + " · " + latest.remoteAddress
          + (latest.phase === "LOUNGE" ? ". Waiting for the host to start the game." : ". Waiting for the board.")
          : "Disconnected from " + latest.remoteAddress + "."
        : latest?.snapshot ? "Connected to " + latest.remoteAddress + "." : "Waiting for the server session…";
    }
  }

  function resumeGame() {
    awaitRemoteBoard = Boolean(latest?.remoteWaiting);
    if (latest?.room && !latest.snapshot) awaitingMatch = true;
    show(latest?.victory ? "result" : latest?.room && !latest.snapshot ? "match" : latest?.remoteWaiting ? "remote" : "game");
  }

  async function post(action, body, namespace = "server") {
    const response = await fetch("/api/" + (namespace ? namespace + "/" : "") + action, {
      method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body)
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error ?? "Server request failed.");
    return result;
  }

  back.addEventListener("click", () => show(latest?.room && ["setup", "game"].includes(current) ? "match" : "home"));
  newGame.addEventListener("click", () => {
    document.querySelector("#host-rules b").textContent = totalWarfare.checked ? "Total Warfare" : "Core Rules";
    hostMaps.load();
    show("host");
  });
  join.addEventListener("click", () => show("join"));
  endPractice.addEventListener("click", async () => {
    if (!latest?.practiceActive || !window.confirm("End this practice game? Your progress will be lost.")) return;
    endPractice.disabled = true;
    try {
      await post("end", {}, "setup");
      location.reload();
    } catch (error) {
      endPractice.disabled = false;
      alert(error.message);
    }
  });
  solo.addEventListener("click", () => {
    practiceNote = "";
    if (practiceIdle) window.configurePublicPractice(practiceIdle);
    window.configureHostedRoster(null);
    show("setup");
  });
  resume.addEventListener("click", resumeGame);
  document.querySelector("#settings-return").addEventListener("click", () => show("home"));
  settingsOpen.addEventListener("click", () => show("settings"));
  connectOpen.addEventListener("click", () => {
    awaitRemoteBoard = false;
    show(latest?.remoteAddress ? "remote" : "connect");
  });
  viewGame.addEventListener("click", resumeGame);
  document.querySelector("#art-mode").addEventListener("click", saveSettings);
  labels.addEventListener("change", saveSettings);
  edgeSlide.addEventListener("change", saveSettings);
  totalWarfare.addEventListener("change", saveSettings);

  connectForm.addEventListener("submit", async event => {
    event.preventDefault();
    if (connecting) return;
    connecting = true;
    const data = new FormData(connectForm);
    const button = connectForm.querySelector("button");
    button.disabled = true;
    connectStatus.textContent = "Establishing a MegaMek connection…";
    renderLauncher();
    try {
      await post("connect", {
        host: String(data.get("host")).trim(), port: Number(data.get("port")), name: String(data.get("player")).trim()
      });
      connected = true;
      awaitRemoteBoard = true;
      connectStatus.textContent = "";
      show(latest?.snapshot ? "game" : "remote");
    } catch (error) {
      connectStatus.textContent = error.message;
    } finally {
      connecting = false;
      button.disabled = false;
      renderLauncher();
    }
  });
  disconnect.addEventListener("click", async () => {
    disconnect.disabled = true;
    try {
      await post("disconnect", {});
      connected = false;
      awaitRemoteBoard = false;
      latest = { setup: true };
      show("home");
    } catch (error) {
      remoteStatus.textContent = error.message;
    } finally {
      disconnect.disabled = false;
    }
  });

  function renderMatch(room) {
    const cap = room.bvLimit === null ? "No force BV cap" : room.bvLimit + " BV per player";
    const supportBudget = room.bspLimit == null ? "Support uses force BV at 20 BV per BSP" : room.bspLimit + " BSP per side";
    matchRules.textContent = (room.scenario ? room.scenario + " | " : "") + room.mapName + " | " + (room.totalWarfare ? "Total Warfare" : "Core Rules") + " | " + cap + " | " + supportBudget + (room.calledShots ? " | Called shots" : "") + (room.optionalRules?.length ? " | " + room.optionalRules.map(value => ruleFields.find(field => field.value === value)?.parentElement.textContent.trim() || value).join(", ") : "") + (room.doubleBlind ? " | Double blind" : "") + (room.tacticalSensors ? " | Tactical sensors" : "") + (room.asyncReports ? " | Independent review" : "") + victorySummary(room.victoryRules) + (room.environment ? " | " + Object.values(room.environment).join(" / ").replaceAll("_", " ") : "") + " | Code " + room.code;
    const url = new URL(location.pathname, location.origin);
    url.searchParams.set("match", room.code);
    if (matchLink.value !== url.href) matchLink.value = url.href;
    matchInvite.hidden = !room.host || room.started;
    const canAssignTeams = room.host && !room.started && !room.starting && room.playerCount != null;
    const players = JSON.stringify([room.players, canAssignTeams]);
    if (matchPlayers.dataset.players !== players) {
      matchPlayers.dataset.players = players;
      matchPlayers.replaceChildren(...room.players.map(player => {
        const item = document.createElement("li");
        item.textContent = player.name + (player.ready ? " - Ready" : " - Building force");
        const zones = ["Scenario zone", "Anywhere", "Northwest", "North", "Northeast", "East", "Southeast",
          "South", "Southwest", "West", "Any edge", "Center"];
        if (canAssignTeams) {
          const team = document.createElement("select");
          team.setAttribute("aria-label", "Team for " + player.name);
          for (let number = 1; number <= 5; number++) team.add(new Option("Team " + number, String(number)));
          team.value = player.team;
          const zone = document.createElement("select");
          zone.setAttribute("aria-label", "Deployment zone for " + player.name);
          zones.forEach((label, index) => zone.add(new Option(label, index - 1)));
          zone.value = player.zone ?? -1;
          const assign = async () => {
            zone.disabled = true;
            team.disabled = true;
            matchError.textContent = "";
            try {
              latest.room = await post("team", { seat: player.id, team: Number(team.value), zone: Number(zone.value) }, "matches");
              renderMatch(latest.room);
            } catch (error) {
              team.value = player.team;
              zone.value = player.zone ?? -1;
              matchError.textContent = error.message;
            } finally {
              team.disabled = zone.disabled = false;
            }
          };
          team.onchange = zone.onchange = assign;
          item.append(" ", team, " ", zone);
        } else if (player.team != null) item.append(" | Team " + player.team + " | " + zones[(player.zone ?? -1) + 1]);
        return item;
      }));
    }
    matchEdit.hidden = room.starting || room.started;
    matchEdit.disabled = matchBusy;
    matchEdit.textContent = room.ready ? "Edit Submitted Force" : "Build Force";
    matchStart.hidden = !room.host || room.started;
    matchStart.disabled = matchBusy || room.starting || room.players.length !== (room.playerCount ?? 2) || room.players.some(player => !player.ready)
      || room.playerCount != null && new Set(room.players.map(player => player.team)).size < 2;
    matchPlay.hidden = !latest.snapshot && !latest.victory;
    matchPlay.textContent = latest.victory ? "View Match Result" : "Return to game";
    matchLeave.hidden = !room.host && room.started;
    matchLeave.disabled = matchBusy || room.starting;
    matchLeave.textContent = room.host ? "Close Match" : "Leave Match";
    const message = room.error ?? (room.connectionLost ? "The native player connection was lost."
      : room.starting ? "Connecting players to MegaMek..."
      : latest.victory ? "Match complete."
      : room.started && !latest.snapshot ? "Waiting for the board..."
      : copiedInvite ? "Invite link copied."
      : !room.started && room.players.length < (room.playerCount ?? 2)
        ? "Waiting for players (" + room.players.length + "/" + (room.playerCount ?? 2) + ")."
      : !room.started && room.playerCount != null && new Set(room.players.map(player => player.team)).size < 2
        ? "Assign players to at least two different teams."
      : room.recovered ? "Recovered from the latest saved phase." : "");
    if (matchStatus.textContent !== message) matchStatus.textContent = message;
  }

  function enterMatch(room) {
    latest = { room, invitesOnly: latest?.invitesOnly };
    awaitingMatch = true;
    copiedInvite = false;
    matchError.textContent = "";
    history.replaceState(null, "", location.pathname);
    show("match");
  }

  for (const [form, action, feedback] of [
    [hostForm, "create", document.querySelector("#match-host-status")],
    [joinForm, "join", document.querySelector("#match-join-status")]
  ]) {
    form.addEventListener("submit", async event => {
      event.preventDefault();
      const fields = new FormData(form);
      if (action === "create" && !hostMaps.layout()) return;
      const button = form.querySelector("button[type=submit]");
      button.disabled = true;
      feedback.textContent = "";
      try {
        const name = String(fields.get("player")).trim();
        const body = action === "create"
          ? { name, layout: hostMaps.layout(), bvLimit: fields.get("cap") === "" ? null : Number(fields.get("cap")),
            doubleBlind: fields.has("doubleBlind"), tacticalSensors: fields.has("tacticalSensors"),
            totalWarfare: preferences().totalWarfare, victoryRules: preferences().victoryRules, environment: preferences().environment, optionalRules: preferences().optionalRules, calledShots: calledShots.checked,
            bspLimit: fields.get("bspLimit") === "" ? null : Number(fields.get("bspLimit")),
            scenario: fields.get("scenario"), playerCount: Number(fields.get("playerCount")), asyncReports: fields.has("asyncReports") }
          : { name, code: String(fields.get("code")).trim() };
        enterMatch(await post(action, body, "matches"));
      } catch (error) {
        feedback.textContent = error.message;
      } finally {
        button.disabled = false;
      }
    });
  }

  matchCopy.addEventListener("click", async () => {
    try {
      await navigator.clipboard.writeText(matchLink.value);
      copiedInvite = true;
      matchError.textContent = "";
      renderLauncher();
    } catch {
      matchLink.focus();
      matchLink.select();
      matchError.textContent = "Copy the selected invite link to share it.";
    }
  });

  async function matchAction(action, success) {
    if (matchBusy) return;
    matchBusy = true;
    matchError.textContent = "";
    renderLauncher();
    try {
      success(await post(action, {}, "matches"));
    } catch (error) {
      matchError.textContent = error.message;
    } finally {
      matchBusy = false;
      renderLauncher();
    }
  }

  matchEdit.addEventListener("click", () => {
    const room = latest.room;
    const edit = (updated, saved) => {
      latest = { room: updated, invitesOnly: latest?.invitesOnly };
      window.configureHostedRoster(updated, saved);
      show("setup");
    };
    if (room.ready) matchAction("unready", updated => edit({ ...updated, strikes: room.strikes }, room.roster));
    else edit(room, room.roster);
  });
  matchStart.addEventListener("click", () => matchAction("start", room => {
    if (!latest.snapshot) latest = { room, invitesOnly: latest?.invitesOnly };
    awaitingMatch = true;
  }));
  matchPlay.addEventListener("click", () => show(latest?.victory ? "result" : "game"));
  const closeMatch = document.querySelector("#close-match");
  matchLeave.addEventListener("click", () => {
    if (!latest.room.host) return leaveMatch();
    const code = latest.room.code;
    closeMatch.returnValue = "";
    closeMatch.addEventListener("close", () => {
      if (closeMatch.returnValue === "close" && latest.room?.code === code && latest.room.host) leaveMatch();
    }, { once: true });
    closeMatch.showModal();
  });
  function leaveMatch() {
    matchAction("leave", () => {
      latest = { setup: true, invitesOnly: latest.invitesOnly };
      awaitingMatch = false;
      window.configureHostedRoster(null);
      show("home");
    });
  }

  window.ttcVictory.onReturn(async () => {
    const completed = latest;
    if (!completed?.victory) return;
    await post("ready", { gameId: completed.gameId, report: "VICTORY" }, "");
    if (completed.canResetSolo) {
      await post("return", {}, "setup");
      window.resetPracticeForm();
      latest = { setup: true, invitesOnly: completed.invitesOnly };
      show("home");
    } else if (completed.room) {
      awaitingMatch = false;
      show("match");
    } else if (completed.remoteAddress) {
      awaitRemoteBoard = false;
      show("remote");
    } else show("home");
  });

  window.ttcLauncher = {
    get preferences() { return preferences(); },
    forceSubmitted(room) {
      latest = { room, invitesOnly: latest?.invitesOnly };
      awaitingMatch = true;
      show("match");
    },
    update(next) {
      const oldRoom = latest?.room;
      practiceIdle = next.practiceIdle;
      if (next.practiceExpired || (latest?.practiceActive && next.setup)) {
        practiceNote = "Practice ended. Start a new game when ready.";
        window.resetPracticeForm();
        show("home");
      }
      const hadResult = Boolean(latest?.victory);
      latest = { ...next, invitesOnly: next.invitesOnly ?? latest?.invitesOnly };
      if (!inviteHandled) {
        inviteHandled = true;
        if (initialInvite && !next.room) show("join");
        else if (next.room && !next.snapshot) {
          awaitingMatch = true;
          show("match");
        }
      }
      if (next.victory && !hadResult && ["home", "game", "match", "remote"].includes(current)) {
        awaitingMatch = false;
        show("result");
      }
      if (!next.victory && current === "result") show(next.room ? "match" : "home");
      if (oldRoom && !next.room && ["match", "setup", "game"].includes(current)) {
        awaitingMatch = false;
        window.configureHostedRoster(null);
        show("home");
      }
      if (current === "match" && awaitingMatch && next.room && next.snapshot) {
        awaitingMatch = false;
        show("game");
      }
      if (!connecting) connected = Boolean(next.remoteAddress);
      if (current === "setup" && next.snapshot) show("game");
      if (current === "remote" && next.snapshot && awaitRemoteBoard) {
        awaitRemoteBoard = false;
        show("game");
      }
      if (current === "game" && next.remoteWaiting) show("remote");
      renderLauncher();
      return current === "game" && Boolean(next.snapshot) && !next.victory;
    }
  };
})();
