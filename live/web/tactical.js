function createTacticalHud() {
  const paths={
   menu:'M3 5h18M3 12h18M3 19h18',signal:'M4 18v2M9 14v6M14 9v11M19 4v16',chat:'M3 4h18v13H9l-5 4v-4H3z M7 9h10M7 12h6',
   hide:'M8 2v6H2M16 2v6h6M2 16h6v6M22 16h-6v6',show:'M2 8V2h6M16 2h6v6M2 16v6h6M22 16v6h-6',
   prev:'M15 5l-7 7 7 7',next:'M9 5l7 7-7 7',undo:'M8 4L2 10l6 6M3 10h12a6 6 0 0 1 0 12h-4',
   path:'M3 18a3 3 0 1 0 6 0a3 3 0 1 0-6 0M9 18h7a3 3 0 0 0 0-6H7a3 3 0 0 1 0-6h13M16 2l4 4-4 4',
   close:'M5 5l14 14M19 5L5 19',units:'M12 2l5 3v6l-5 3-5-3V5z M7 11l-5 3v5l5 3 5-3v-5M17 11l5 3v5l-5 3-5-3',
   status:'M12 2l9 4v6q-1 6-9 10-8-4-9-10V6z M12 7v10M7 11h10',
   radar:'M21 12a9 9 0 1 1-9-9 M17 12a5 5 0 1 1-5-5M12 12l8-9M12 12h.1',
   log:'M5 3h14v18H5z M9 8h6M9 12h6M9 16h4',
   center:'M4 12a8 8 0 1 0 16 0a8 8 0 1 0-16 0M12 1v6M12 17v6M1 12h6M17 12h6',
   plus:'M4 12h16M12 4v16',minus:'M4 12h16',
   pan:'M12 2v20M2 12h20M8 6l4-4 4 4M8 18l4 4 4-4M6 8l-4 4 4 4M18 8l4 4-4 4'
  }
  const icon=k=>'<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linejoin="round" stroke-linecap="round" stroke-width="1.8" aria-hidden="true"><path d="'+paths[k]+'"/></svg>'
  const get = id => document.getElementById(id);
  const game = get("tactical");
  const panel = get("game-panel");
  const reviewMove = get("move-review");
  const pilot = get("game-unit");
  const names = { menu: "Game menu", roster: "Units", round: "Turn details", log: "Battle log" };
  let online = false;
  let lastGame;
  let lastPhase;
  let roster = [];
  let opener;
  let question;
  const text = (node, value) => {
    if (node.textContent !== value) node.textContent = value;
  };
  for (const button of game.querySelectorAll("[data-icon]")) {
    const title = button.getAttribute("aria-label") || button.textContent.trim();
    button.setAttribute("aria-label", title);
    button.title = title;
    button.insertAdjacentHTML("afterbegin", icon(button.dataset.icon));
  }
  const chat = game.querySelector("[data-comms]");
  chat.insertAdjacentHTML("afterbegin", icon("chat"));

  function showPanel(source) {
    opener = source;
    const name = source.dataset.panel;
    text(get("game-panel-title"), names[name]);
    for (const section of panel.querySelectorAll("[data-content]")) section.hidden = section.dataset.content !== name;
    panel.showModal();
  }
  for (const button of game.querySelectorAll("[data-panel]")) {
    button.setAttribute("aria-haspopup", "dialog");
    button.addEventListener("click", () => showPanel(button));
  }
  get("close-game-panel").addEventListener("click", () => panel.close());
  panel.addEventListener("click", event => {
    if (event.target !== panel) return;
    const r = panel.getBoundingClientRect();
    if (event.clientX < r.left || event.clientX > r.right || event.clientY < r.top || event.clientY > r.bottom) panel.close();
  });
  panel.addEventListener("close", () => {
    if (!game.hidden && !document.querySelector("dialog[open]") && !weaponsPanel.classList.contains("open")) opener?.focus({ preventScroll: true });
  });
  get("return-menu").addEventListener("click", () => {
    panel.close();
    get("launcher-back").click();
  });
  controls.addEventListener("click", event => {
    if (event.target.closest("button") && panel.open) panel.close();
  }, true);

  // A status sheet is informational. Consume the outside tap that dismisses it.
  mapViewport.addEventListener("click", event => {
    if (drawer !== "status" || game.classList.contains("map-only") || event.detail === 0) return;
    event.stopImmediatePropagation();
    dismissDrawer();
  }, true);
  function mapOnly(hide) {
    game.classList.toggle("map-only", hide);
    get("restore-hud").hidden = !hide;
    (hide ? get("restore-hud") : get("hide-hud")).focus({ preventScroll: true });
  }
  get("hide-hud").onclick = () => mapOnly(true);
  get("restore-hud").onclick = () => mapOnly(false);
  document.addEventListener("keydown", event => {
    if (game.hidden || game.closest("[inert]") || event.defaultPrevented || event.repeat ||
        event.altKey || event.ctrlKey || event.metaKey || document.querySelector("dialog[open]") ||
        event.target.closest("input,select,textarea,[contenteditable]")) return;
    const hidden = game.classList.contains("map-only");
    if (event.key.toLowerCase() === "h") mapOnly(!hidden);
    else if (event.key === "Escape" && hidden) mapOnly(false);
    else if (event.key === "Escape" && weaponsPanel.classList.contains("open") && !weaponsPanel.contains(event.target)) dismissDrawer();
    else return;
    event.preventDefault();
  });
  function choose(id) {
    controls.querySelector('[data-unit-id="' + id + '"]')?.click();
  }
  function step(delta) {
    const index = roster.findIndex(unit => unit.id === selected);
    if (roster.length === 1 && index === 0) { recenterMap(); return; }
    const next = roster[index < 0 ? (delta > 0 ? 0 : roster.length - 1) : (index + delta + roster.length) % roster.length];
    if (next) {
      choose(next.id);
      if (selected === next.id) recenterMap();
    }
  }
  get("game-prev").onclick = () => step(-1);
  get("game-next").onclick = () => step(1);
  pilot.onclick = () => {
    if (!statusHud.hidden) statusHud.click();
    else get("show-units").click();
  };
  get("game-undo").onclick = () => {
    if (drawer === "movement" && moveDraft?.route.length && !pending && !sending) undoMoveHex();
  };
  function connection(ok) {
    const recovering = !online && ok && lastGame === state?.gameId;
    online = ok;
    if (recovering && drawer === "movement" && moveDraft && !sending && !pending) plotMovement({});
    get("game-warning").hidden = ok;
    text(get("game-net").querySelector("small"), ok ? "Online" : "Offline");
    text(get("game-connection"), (ok ? "Connected" : "Reconnecting") +
      (state?.room ? " / Match " + state.room.code : state?.remoteAddress ? " / " + state.remoteAddress : " / Local game"));
    if (!ok && reviewMove.open) reviewMove.close("cancel");
  }
  function canMove(unit, order) {
    if (!online || !unit || unit.id !== selected || !order || pending || sending || state.snapshot.phase !== "MOVEMENT") return false;
    if (order === destination) return unit.movable && adjacent(unit, order);
    const direction = order.transport?.direction;
    return drawer === "movement" && moveDraft === order && (unit.movable || unit.canPlan) &&
      !plottingMove && movePreview?.canCommit && (direction == null || movePreview.unloadSites?.some(site => site.direction === direction));
  }
  function askMove(unit, order) {
    if (reviewMove.open || !canMove(unit, order)) return;
    const snapshot = state.snapshot;
    question = { game: state.gameId, round: snapshot.round, turn: snapshot.turn, revision: state.revision, id: unit.id, order,
      x: unit.x, y: unit.y, movable: unit.movable };
    const verb = unit.movable ? "Commit move" : "Queue move";
    const mode = order.mode && order.mode !== "AUTO" ? order.mode : movePreview?.movementType?.replace(/^MOVE_/, "");
    text(get("move-review-title"), verb + "?");
    text(get("move-review-text"), [unitName(unit) + " #" + unit.id, mode, order.maneuver && maneuverLabel(order.maneuver, unit),
      order.flight?.length ? order.flight.map(step => flightLabels[step] ?? (/^(LAUNCH|UNDOCK)\//.test(step) ? "Release " + step.split(",").length : /^(RECOVER|DOCK|JOIN)\//.test(step) ? step.replace("/", " #") : unit.movement.flight.maneuvers?.find(m => m.id === Number(step.split("/")[1]))?.name ?? "Maneuver")).join(" / ") : null,
      order.handling?.label, order.posture?.replaceAll("_", " "), order.climb != null && (order.climb ? "Climb on" : "Climb off"),
      order.convertTo != null && "Convert to " + unit.conversion.forms.find(form => form.id === order.convertTo)?.name,
      order.impactTarget != null && (order.mode === "JUMP" ? "DFA" : "Charge") + " #" + order.impactTarget + " / " + movePreview?.impactRoll + "+", order.unjam && (state.totalWarfare ? "Clear jam instead of firing" : "Clear jam"),
      label(unit.x, unit.y) + " \u2192 " + label(order.x, order.y),
      order.torsoOffset && movePreview ? "Planned torso " + facings[(movePreview.facing + order.torsoOffset + 6) % 6] : null,
      movePreview && movePreview.used + " MP / facing " + facings[movePreview.facing]].filter(Boolean).join("  \u00b7  "));
    reviewMove.returnValue = "";
    reviewMove.showModal();
  }
  function currentQuestion() {
    const q = question;
    const unit = state.snapshot.units.find(entry => entry.id === q?.id);
    return q && q.game === state.gameId && q.round === state.snapshot.round && q.turn === state.snapshot.turn && q.revision === state.revision &&
      unit && unit.x === q.x && unit.y === q.y && unit.movable === q.movable && canMove(unit, q.order);
  }
  reviewMove.addEventListener("close", () => {
    const order = question;
    const accepted = !game.hidden && reviewMove.returnValue === "confirm" && currentQuestion();
    question = undefined;
    if (accepted) submitMove(order.id, order.order);
    else if (!game.hidden && online && reviewMove.returnValue === "confirm") {
      message = "The turn changed. Review the route before committing.";
      render();
    }
  });
  function renderHud(active, deploying) {
    const snap = state.snapshot;
    if (lastGame !== state.gameId || lastPhase !== snap.phase) {
      if (panel.open) panel.close();
      if (game.classList.contains("map-only")) mapOnly(false);
      lastGame = state.gameId;
      lastPhase = snap.phase;
    }
    if (reviewMove.open && !currentQuestion()) {
      reviewMove.close("cancel");
      if (moveDraft && drawer === "movement" && active?.movement && !plottingMove) plotMovement({});
    }
    text(get("game-round"), snap.round ? "Round " + String(snap.round).padStart(2, "0") : "Pregame");
    text(get("game-stage"), phaseName(snap.phase));
    const actor = snap.turn === "Your turn" ? state.player || snap.turn : snap.turn?.replace(/'s turn$/, "");
    text(get("game-turn"), actor || (snap.canPass ? "Orders" : "Resolving"));
    get("game-phase").title = [phase.textContent, snap.turn].filter(Boolean).join(" / ");
    text(get("round-details"), get("game-phase").title);
    text(get("turn-details"), status.textContent);
    text(get("condition-details"), snap.conditions ?? "");
    text(get("bot-details"), get("princess-status").hidden ? "" : get("princess-status").textContent);
    get("log-empty").hidden = [review, reviewPhase, reviewPhysical, sitrepButton].some(b => !b.hidden);
    get("game-log").classList.toggle("unread", get("log-empty").hidden);
    const friends = snap.units.filter(unit => unit.friendly);
    const waiting = snap.deployments ?? [];
    roster = [...waiting, ...friends];
    const current = deploying ?? active;
    const locked = Boolean(sending || shotPending || deploymentPending || pending && !moveWaitingForTurn());
    get("game-prev").disabled = get("game-next").disabled = locked || !roster.length;
    get("game-phase").setAttribute("aria-label", "Turn details / " + get("game-phase").title);
    text(get("game-progress"), waiting.length ? waiting.length + " awaiting deployment" :
      snap.phase === "MOVEMENT" ? friends.filter(unit => unit.moved).length + " of " + friends.length + " friendly units moved" :
      friends.length + " friendly units");
    const name = current ? (deploying ? deploying.name : unitName(current)) : "Select unit";
    text(pilot.querySelector("strong"), name);
    text(pilot.querySelector("small"), active ? label(active.x, active.y) + " / #" + active.id :
      deploying ? "Deploy / #" + deploying.id : get("game-progress").textContent);
    pilot.title = current ? name + " / Unit " + current.id : "Open units";
    const avatar = pilot.querySelector("img");
    avatar.hidden = !current?.sprite;
    if (current?.sprite && avatar.getAttribute("src") !== current.sprite) avatar.src = current.sprite;
    const moving = drawer === "movement" && !!moveDraft && !mvnt.hidden;
    if (!online) {
      for (const control of [mvnt, deployHud, wpns, phys, phasePass]) control.disabled = true;
    }
    const undo = get("game-undo");
    undo.hidden = !moving;
    undo.disabled = locked || !moveDraft?.route.length;
    if (moving) {
      confirm.hidden = false;
      confirm.disabled = !canMove(active, moveDraft);
      text(confirm, active.movable ? "Commit move" : "Queue move");
      const mode = moveDraft.mode === "AUTO" ? (movePreview?.movementType === "MOVE_RUN" ? "Run" : "Walk") : moveDraft.mode;
      text(mvnt, mode + (movePreview ? " / " + movePreview.used + " MP" : ""));
    } else {
      text(mvnt, "MVNT");
      text(confirm, "Commit move");
      confirm.hidden = snap.phase !== "MOVEMENT" || !destination;
      confirm.disabled = !canMove(active, destination);
    }
    if (!online) confirm.disabled = true;
    const chooseUnit = get("choose-unit");
    chooseUnit.hidden = (!waiting.length && (!!active || !friends.length)) || !deployHud.hidden || !!deploying;
    text(chooseUnit, waiting.length ? "Deploy unit" : "Select unit");
    status.classList.toggle("important", Boolean(message || pending || sending || deploymentPending));
  }
  function leave() {
    if (panel.open) panel.close();
    if (reviewMove.open) reviewMove.close("cancel");
  }
  const pathLayer = document.createElementNS(svgNamespace, "svg");
  pathLayer.classList.add("draft-line");
  pathLayer.setAttribute("aria-hidden", "true");
  pathLayer.setAttribute("viewBox", "0 0 100 100");
  pathLayer.setAttribute("preserveAspectRatio", "none");
  board.append(pathLayer);
  const lines = ["border", "core"].map(name => {
    const line = document.createElementNS(svgNamespace, "polyline");
    line.classList.add(name);
    pathLayer.append(line);
    return line;
  });
  function route(unit, width, height) {
    const points = unit && drawer === "movement" && moveDraft?.route.length
      ? [unit, ...moveDraft.route].map(p => layout(p.x, p.y, width, height).join(",")).join(" ") : "";
    if (lines[0].getAttribute("points") !== points) {
      for (const line of lines) line.setAttribute("points", points);
    }
    pathLayer.classList.toggle("invalid", Boolean(previewError));
  }
  function keyboardSize() {
    const viewport = window.visualViewport;
    if (!viewport || viewport.scale !== 1) return;
    document.documentElement.style.setProperty("--hud-height", viewport.height + "px");
  }
  window.visualViewport?.addEventListener("resize", keyboardSize);
  keyboardSize();
  return { render: renderHud, connection, askMove, leave, route };
}
