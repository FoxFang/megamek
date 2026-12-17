const board = document.querySelector("#board");
const cancelQueuedMove = document.querySelector("#cancel-queued-move");
const mapViewport = document.querySelector("#map-viewport");
const gestureDebug = new URLSearchParams(location.search).get("gestureDebug");
if (gestureDebug === "baseline" || gestureDebug === "owned") {
  if (gestureDebug === "owned") mapViewport.style.touchAction = "none";
  import("./gesture-debug.js").then(({ installGestureDebug }) => {
    installGestureDebug(mapViewport, () => ({
      mode: mapGesture?.mode ?? null,
      contacts: [...mapPointers.keys()],
      suppressClick: suppressMapClick,
      zoom: mapZoom
    }));
  }).catch(console.error);
}
const mapControls = document.querySelector("#map-controls");
const mapPan = document.querySelector("#map-pan");
const mapIn = document.querySelector("#map-in");
const mapOut = document.querySelector("#map-out");
const mapCenter = document.querySelector("#map-center");
const phase = document.querySelector("#phase");
const turn = document.querySelector("#turn");
const phasePass = document.querySelector("#phase-pass");
const reviewPhase = document.querySelector("#review-phase");
let postingPhase = false;
const status = document.querySelector("#status");
const controls = document.querySelector("#units");
const confirm = document.querySelector("#confirm");
const wpns = document.querySelector("#wpns");
const strikeHud = document.querySelector("#strike-hud");
const strikeDialog = document.querySelector("#strike-dialog");
const strikeLevel = document.querySelector("#strike-level");
const strikeLevelChoice = document.querySelector("#strike-level-choice");
const strikeConfirm = document.querySelector("#strike-confirm");
const strikeError = document.querySelector("#strike-error");
let strikeTargeting = false;
let strikeDraftIsAir = false;
let airTargeting = false;
let hostedAirCard;
let aerospacePending = false;
let aerospaceViewKey;
const aerospacePanel = document.querySelector("#hosted-aerospace");

function activeAirInventory(frame) {
  return hostedAirCard ? frame?.hostedAerospace?.offense.find(option => option.card === hostedAirCard)?.inventory
    : frame?.airStrike;
}
let strafeTargeting = false;
let mineTargeting = false;
let strikeDraftIsMine = false;
const supportMine = document.querySelector("#support-assets-mine");
let strafeDraft = [];
let strafePending = false;
const supportStrafe = document.querySelector("#support-assets-strafe");
const supportCommitStrafe = document.querySelector("#support-assets-commit-strafe");
let airQueuedGame;
const supportDialog = document.querySelector("#support-assets-dialog");
const supportCancelSelection = document.querySelector("#support-assets-cancel-selection");
const supportIntercept = document.querySelector("#support-assets-intercept");
const supportHoldCover = document.querySelector("#support-assets-hold-cover");
let coverPending = false;
const supportAir = document.querySelector("#support-assets-air");
const supportSelect = document.querySelector("#support-assets-select");
const artillerySpotters = document.querySelector("#artillery-spotters");
const tagPanel = document.querySelector("#asset-tag");
let tagViewKey;
let tagPending = false;
let targetingSpotter;
let targetingAssetArtillery;
let strikeDraftIsSpot = false;
let spotterViewKey;
const supportConfirm = document.querySelector("#support-assets-confirm");
const supportStatus = document.querySelector("#support-assets-status");
const supportError = document.querySelector("#support-assets-error");
let designationMode = false;
const designationHexes = new Map();

function artillerySheet({ x, y }) {
  const grid = state.artilleryGrid;
  if (!grid) return 0;
  return Math.floor(y * grid.rows / grid.height) * grid.columns + Math.floor(x * grid.columns / grid.width);
}

function fullArtillerySheets() {
  const counts = new Map();
  const add = cell => {
    const sheet = artillerySheet(cell);
    counts.set(sheet, (counts.get(sheet) ?? 0) + 1);
  };
  for (const card of state.artilleryCards ?? []) card.designated.forEach(add);
  designationHexes.forEach(add);
  return new Set([...counts].filter(([, total]) => total >= 5).map(([sheet]) => sheet));
}

function containsHex(hexes, x, y) {
  return hexes.some(hex => x === hex.x && y === hex.y);
}
let strikeDraft;
let strikeQueued;
const artilleryPicker = document.querySelector("#artillery-purchase");
artilleryPicker.onchange = () => {
  const choice = state.artilleryCards.find(card => card.slot === Number(artilleryPicker.value));
  if (!choice || state.artillery.setupRequired) return;
  state.artillery = choice;
  strikeTargeting = false;
  renderSupportInventory();
};
const mvnt = document.querySelector("#mvnt");
const deployHud = document.querySelector("#deploy-hud");
const hideMovement = document.querySelector("#hide-mvnt");
const phys = document.querySelector("#phys");
const statusHud = document.querySelector("#status-hud");
const weaponsPanel = document.querySelector("#weapons-panel");
const weaponsTitle = document.querySelector("#weapons-title");
const weaponsContent = document.querySelector("#weapons-content");
const closeWeapons = document.querySelector("#close-weapons");
const review = document.querySelector("#review");
const reviewPhysical = document.querySelector("#review-physical");
const resultsTitle = document.querySelector("#results-title");
const results = document.querySelector("#results");
const combatReport = document.querySelector("#combat-report");

let drawer;
let deploymentDraft;
let deploymentPending;
let moveDraft;
let movePreview;
let plottingMove = false;
let movementControlsHidden = false;
let mapZoom = 1;
let mapKey;
const mapPointers = new Map();
let mapGesture;
let suppressMapClick = false;
let edgeFrame;
let physicalAttack;
let physicalFacing;
let target;
let firePlan;
const firePlanDialog = document.querySelector("#fire-plan");
let options = [];
const armed = new Set();
let shotPending;
let previewError = "";
const seenReports = new Set();
let currentReport;
let previewEpoch = 0;
const unitName = unit => unit.friendly || state?.princess || state?.remoteAddress || state?.room ? unit.name : "Range target";

let state;
let selected;
let destination;
let pending;
let sending = false;
let message = "";
const hexes = new Map();
let terrainArtUrl;
const sprites = new Map();
const renderedUnits = new Map();
const spriteTravel = new Map();
const reduceMotion = window.matchMedia("(prefers-reduced-motion: reduce)");

function cancelSpriteTravel(id) {
  for (const animation of spriteTravel.get(id) ?? []) animation.cancel();
  spriteTravel.delete(id);
}

function animateUnit(sprite, unit, previous, route, width, height, left, top) {
  if (!previous || !route || route.sequence === previous.sequence || reduceMotion.matches
    || previous.x !== route.origin.x || previous.y !== route.origin.y
    || previous.facing !== route.origin.facing) return;
  const points = [route.origin, ...route.steps];
  const positions = points.map(point => {
    const [x, y] = layout(point.x, point.y, width, height);
    return { left: x + "%", top: y + "%" };
  });
  positions[0] = { left: previous.left + "%", top: previous.top + "%" };
  positions[positions.length - 1] = { left: left + "%", top: top + "%" };
  let angle = points[0].facing * 60;
  const rotations = points.map((point, index) => {
    if (index) angle += ((point.facing - points[index - 1].facing + 9) % 6 - 3) * 60;
    return { rotate: angle + "deg" };
  });
  const duration = Math.min(1800, 140 * route.steps.length);
  cancelSpriteTravel(unit.id);
  const animations = [sprite.animate(positions, { duration }), sprite.firstChild.animate(rotations, { duration })];
  spriteTravel.set(unit.id, animations);
  animations[0].addEventListener("finish", () => {
    if (spriteTravel.get(unit.id) === animations) spriteTravel.delete(unit.id);
  }, { once: true });
}

reduceMotion.addEventListener("change", event => {
  if (event.matches) for (const id of spriteTravel.keys()) cancelSpriteTravel(id);
});
const svgNamespace = "http://www.w3.org/2000/svg";
const firingOverlay = document.createElementNS(svgNamespace, "svg");
firingOverlay.classList.add("firing-overlay");
firingOverlay.setAttribute("aria-hidden", "true");
board.append(firingOverlay);
let firingOverlayView;
const facingMarker = document.createElement("div");
facingMarker.className = "facing-marker";
facingMarker.hidden = true;
facingMarker.setAttribute("aria-hidden", "true");
board.append(facingMarker);
const facings = ["N", "NE", "SE", "S", "SW", "NW"];

const radar = window.createRadar({
  snapshot: () => state?.snapshot,
  viewport: mapViewport,
  board,
  layout,
  center: centerMap
});

const key = (x, y) => x + "," + y;
const label = (x, y) => String(x + 1).padStart(2, "0") + String(y + 1).padStart(2, "0");

function layout(x, y, width, height) {
  return window.radarHexCenter(x, y, width, height);
}

function deploymentFacing(x, y, width, height, fallback) {
  const east = ((width - 1) / 2 - x) * 0.75;
  const south = ((height - 1) / 2 + (width > 1 ? 0.25 : 0) - y - (x % 2) * 0.5)
    * Math.sqrt(3) / 2;
  if (east === 0 && south === 0) return fallback;
  return (Math.round(Math.atan2(east, -south) / (Math.PI / 3)) + 6) % 6;
}

function renderFiringLines(units, width, height) {
  const lines = (state.firingLines ?? []).flatMap(line => {
    const attacker = units.find(unit => unit.id === line.unit);
    const targetUnit = units.find(unit => unit.id === line.target);
    return attacker && targetUnit ? [{ attacker, targetUnit, weapons: line.weapons }] : [];
  });
  const view = JSON.stringify([width, height, lines]);
  if (firingOverlayView === view) return;
  firingOverlayView = view;
  firingOverlay.replaceChildren();
  firingOverlay.setAttribute("viewBox", "0 0 " + width + " " + height * Math.sqrt(3) / 2);
  for (const { attacker, targetUnit, weapons } of lines) {
    const [x1, y1] = layout(attacker.x, attacker.y, width, height);
    const [x2, y2] = layout(targetUnit.x, targetUnit.y, width, height);
    const startX = x1 * width / 100;
    const startY = y1 * height * Math.sqrt(3) / 200;
    const endX = x2 * width / 100;
    const endY = y2 * height * Math.sqrt(3) / 200;
    const line = document.createElementNS(svgNamespace, "line");
    line.setAttribute("x1", startX);
    line.setAttribute("y1", startY);
    line.setAttribute("x2", endX);
    line.setAttribute("y2", endY);
    const count = document.createElementNS(svgNamespace, "text");
    count.setAttribute("x", (startX + endX) / 2);
    count.setAttribute("y", (startY + endY) / 2);
    count.textContent = weapons;
    firingOverlay.append(line, count);
  }
}

function adjacent(unit, x, y) {
  if (unit.x === x) return Math.abs(unit.y - y) === 1;
  return Math.abs(unit.x - x) === 1 && (unit.y === y || unit.y + (unit.x % 2 ? 1 : -1) === y);
}

function moveWaitingForTurn() {
  return Boolean(pending && state?.actions[pending]?.status === "waiting");
}

let mapDraftKey;
let mapDraft = [];
function mapOrderKey(game) {
  const snap = game?.snapshot;
  return snap?.mapOrders ? JSON.stringify([game.gameId, snap.round, snap.phase, snap.mapOrders.unit]) : null;
}

function reviewMapOrders(x, y) {
  const draftKey = mapOrderKey(state);
  const orders = state.snapshot.mapOrders;
  const dialog = document.querySelector("#pre-orders");
  const rows = dialog.querySelector(".assignments");
  const submit = dialog.querySelector("[value=commit]");
  const cancel = dialog.querySelector("[value=cancel]");
  const placing = x != null;
  const draft = mapDraft.slice();
  dialog.querySelector("h2").textContent = orders.title + (placing ? " / " + label(x, y) : "");
  const select = document.createElement("select");
  select.setAttribute("aria-label", "Order");
  const fields = document.createElement("div");
  let item;
  function configure() {
    fields.replaceChildren();
    const choice = orders.choices.find(c => c.id === Number(select.value));
    if (!choice) return;
    item = { x, y, id: choice.id, density: 5, setting: 10, depth: 0 };
    for (const [name, title, min, max, step] of [["density", "Density", 5, 30, 5],
      ["setting", "Weight setting", 10, 200, 1], ["depth", "Depth (0 on land)", 0, null, 1]]) {
      if (!choice[name]) continue;
      const row = document.createElement("label");
      const field = document.createElement("input");
      Object.assign(field, { type: "number", required: true, min, step, value: item[name] });
      if (max != null) field.max = max;
      field.oninput = () => { item[name] = field.valueAsNumber; };
      row.append(title, field);
      fields.append(row);
    }
    if (choice.ammo.length) {
      const ammo = document.createElement("select");
      ammo.setAttribute("aria-label", "Ammunition");
      for (const bin of choice.ammo) ammo.add(new Option(bin.name + " #" + bin.id + " (" + bin.remaining + ")", bin.id));
      ammo.onchange = () => { item.ammo = Number(ammo.value); };
      ammo.onchange();
      fields.append(ammo);
    }
  }
  function draw() {
    rows.replaceChildren();
    const available = [];
    for (const choice of orders.choices) {
      const used = draft.filter(d => d.id === choice.id);
      const left = choice.count - used.length;
      const name = choice.name + (state.snapshot.phase === "TARGETING" ? " #" + choice.id : "") + " (" + left + " left)";
      if (!placing) rows.append(name, document.createElement("br"));
      if (left > 0 && !used.some(d => d.x === x && d.y === y)) available.push(new Option(name, choice.id));
    }
    for (const entry of draft) {
      const choice = orders.choices.find(c => c.id === entry.id);
      const row = document.createElement("p");
      const remove = document.createElement("button");
      remove.type = "button";
      remove.textContent = "Remove";
      remove.onclick = () => { draft.splice(draft.indexOf(entry), 1); draw(); };
      const bin = choice.ammo.find(a => a.id === entry.ammo);
      row.append(label(entry.x, entry.y) + " / " + choice.name + (bin ? " / " + bin.name + " #" + bin.id : "")
        + (choice.density ? " / density " + entry.density : "") + (choice.setting ? " / " + entry.setting + " t" : "")
        + (entry.depth ? " / depth " + entry.depth : "") + " ", remove);
      rows.append(row);
    }
    if (placing && available.length) {
      select.replaceChildren(...available);
      select.onchange = configure;
      rows.append(select, fields);
      configure();
    } else {
      item = null;
      rows.append(placing ? "No further orders available here." : "Return to the map to add orders by tapping a hex.");
    }
    cancel.textContent = "Back to map";
    submit.textContent = placing ? (item ? "Add to draft" : "Save draft") : draft.length ? "Submit orders" : "Pass without orders";
  }
  draw();
  dialog.returnValue = "";
  dialog.showModal();
  return new Promise(resolve => dialog.addEventListener("close", () => {
    submit.textContent = "Submit orders";
    cancel.textContent = "Cancel";
    if (mapOrderKey(state) !== draftKey) return resolve(false);
    if (dialog.returnValue === "commit" && item) draft.push(item);
    mapDraft = draft;
    message = "";
    render();
    resolve(!placing && dialog.returnValue === "commit");
  }, { once: true }));
}

const objectiveDraft = new Map();
let objectiveGame;
function pickHex(x, y, unitId) {
  if (state.snapshot.mapOrders) {
    if (!postingPhase) reviewMapOrders(x, y);
    return;
  }
  if (state.snapshot.phase === "VICTORY_SETUP") {
    if (!state.snapshot.canPass || postingPhase) return;
    if (containsHex(state.snapshot.objectives ?? [], x, y)) {
      message = "An objective already occupies " + label(x, y);
    } else {
      const key = x + "," + y;
      if (objectiveDraft.has(key)) objectiveDraft.delete(key);
      else objectiveDraft.set(key, { x, y, radius: 0, points: 1 });
      message = "Tap a hex to add or remove a point. Review objectives to set radius and points.";
    }
    render();
    return;
  }
  if (targetingAssetArtillery != null) {
    const gun = state.assetArtillery?.find(option => option.unit === targetingAssetArtillery.unit && option.structure === targetingAssetArtillery.structure);
    if (!gun?.legal.some(hex => hex.x === x && hex.y === y)) {
      message = "Choose a highlighted hex in the artillery arc.";
      render();
      return;
    }
    targetingAssetArtillery = undefined;
    strikeDraft = { gameId: state.gameId, round: state.snapshot.round, unit: gun.unit, x, y, assetArtillery: true,
      structure: gun.structure, canTargetRoof: gun.roofs?.some(hex => hex.x === x && hex.y === y) };
    strikeDraftIsAir = strikeDraftIsMine = false;
    openStrikeConfirmation(gun.artillery, "Fire at " + label(x, y) + " this round");
    return;
  }
  if (targetingSpotter != null) {
    strikeDraft = { gameId: state.gameId, round: state.snapshot.round, unit: targetingSpotter, x, y };
    targetingSpotter = undefined;
    strikeDraftIsAir = strikeDraftIsMine = false;
    openStrikeConfirmation("Artillery spotting", "Spot hex " + label(x, y) + " this round", true);
    return;
  }
  if (mineTargeting && state.minefield?.setupRequired) {
    const terrain = state.snapshot.terrain?.[x * state.snapshot.height + y];
    if (terrain?.terrain === "water") {
      message = "Choose a land hex for the minefield.";
      render();
      return;
    }
    mineTargeting = false;
    strikeDraftIsMine = true;
    strikeDraftIsAir = false;
    strikeDraft = { gameId: state.gameId, x, y, slot: state.minefield.slot };
    openStrikeConfirmation("Minefield", "Place privately at " + label(x, y));
    return;
  }
  if (strafeTargeting && state.strafing?.canDeclare) {
    const last = strafeDraft.at(-1);
    if (last?.x === x && last?.y === y) strafeDraft.pop();
    else if (strafeDraft.length < 5) strafeDraft.push({ x, y });
    message = strafeDraft.length + " strafing hexes selected. Open Support Assets to declare.";
    render();
    return;
  }
  const air = activeAirInventory(state);
  if (airTargeting && air?.canDeclare) {
    const defender = state.snapshot.units.find(unit => (unitId == null || unit.id === unitId)
      && unit.x === x && unit.y === y && air.targets.includes(unit.id));
    const structure = containsHex(air.structures, x, y);
    if (!defender && !structure) {
      message = "Choose a highlighted unit or structure.";
      render();
      return;
    }
    airTargeting = false;
    strikeDraft = { gameId: state.gameId, id: crypto.randomUUID(), round: state.snapshot.round,
      ...(structure ? { x, y } : { target: defender.id }), ...(hostedAirCard ? { card: hostedAirCard } : {}) };
    strikeDraftIsAir = true;
    strikeDraftIsMine = false;
    openStrikeConfirmation(air.name, (structure ? "Hex " + label(x, y) : defender.name) + " | Resolves this round");
    return;
  }
  if (designationMode && state.artillery?.setupRequired) {
    const key = x + "," + y;
    if (designationHexes.has(key)) designationHexes.delete(key);
    else if (fullArtillerySheets().has(artillerySheet({x, y}))) {
      message = "Five hexes are already designated on that sheet. Choose another sheet.";
      render();
      return;
    } else if (designationHexes.size < state.artillery.quota && containsHex(state.artillery.legalHexes, x, y)) {
      designationHexes.set(key, { x, y });
    } else if (!containsHex(state.artillery.legalHexes, x, y)) {
      message = "Choose a highlighted artillery hex.";
      render();
      return;
    }
    message = designationHexes.size + " of " + state.artillery.quota + " artillery hexes selected. Open Support Assets to confirm.";
    render();
    return;
  }
  if (strikeTargeting && state.artillery?.canDeclare) {
    const auto = containsHex(state.artillery.designated, x, y);
    if (state.artillery.designatedOnly && !auto) {
      message = "Choose one of the marked artillery hexes.";
      render();
      return;
    }
    strikeTargeting = false;
    strikeDraft = { gameId: state.gameId, id: crypto.randomUUID(), round: state.snapshot.round, x, y };
    strikeDraftIsAir = false;
    strikeDraftIsMine = false;
    strikeDraft.slot = state.artillery.slot;
    openStrikeConfirmation(state.artillery.name, "Target " + label(x, y) + " | Arrives next round"
      + (auto ? " | Predesignated" : state.artillery.requiresTag ? " | Needs friendly TAG on arrival" : ""));
    return;
  }
  if ((pending && !moveWaitingForTurn()) || sending || shotPending || deploymentPending) return;
  if (drawer === "deployment") {
    const unit = state.snapshot.deployments.find(unit => unit.id === selected);
    if (unit?.zone.some(hex => hex.x === x && hex.y === y)) {
      const { width, height } = state.snapshot;
      const facing = deploymentDraft.facingOverride
        ? deploymentDraft.facing : deploymentFacing(x, y, width, height, unit.facing);
      deploymentDraft = { ...deploymentDraft, x, y, facing };
      message = "";
    } else message = "Choose an open highlighted deployment hex.";
    render();
    return;
  }
  const occupants = state.snapshot.units.filter(unit => unit.x === x && unit.y === y);
  const targeting = drawer === "weapons" || drawer === "physical";
  const occupant = unitId === undefined
    ? (targeting ? occupants.find(unit => !unit.friendly) : occupants.find(unit => unit.movable)) ?? occupants[0]
    : occupants.find(unit => unit.id === unitId);
  if (drawer === "movement") {
    traceHex(x, y);
    return;
  }
  if (occupant && (drawer === "weapons" || drawer === "physical") && !occupant.friendly) {
    chooseTarget(occupant.id);
    return;
  }
  if (occupant) {
    if (drawer === "status" && occupant.id !== selected) {
      resetDrawer();
      drawer = "status";
    } else if (drawer !== "status") resetDrawer();
    selected = occupant.id;
    destination = undefined;
  } else {
    const unit = state.snapshot.units.find(unit => unit.id === selected);
    if (!unit?.movable || !adjacent(unit, x, y)) return;
    if (unit.movement && !drawer) {
      toggleDrawer("movement");
      traceHex(x, y);
      return;
    }
    destination = { x, y };
  }
  message = "";
  render();
}

function showTerrainArt(url, changedMap) {
  if (changedMap) {
    board.classList.remove("has-native-art");
    board.style.removeProperty("background-image");
    terrainArtUrl = undefined;
  }
  if (!url || terrainArtUrl === url) return;
  terrainArtUrl = url;
  const image = new Image();
  image.onload = () => {
    if (terrainArtUrl !== url) return;
    board.style.backgroundImage = "url(" + JSON.stringify(url) + ")";
    board.classList.add("has-native-art");
  };
  image.onerror = () => {
    if (terrainArtUrl !== url) return;
    board.style.removeProperty("background-image");
    board.classList.remove("has-native-art");
  };
  image.src = url;
}

const sitrep = document.querySelector("#sitrep");
const sitrepButton = document.querySelector("#sitrep-hud");
function renderSitrep() {
  const info = state?.sitrep;
  sitrepButton.hidden = !info;
  if (!info) {
    if (sitrep.open) sitrep.close();
    return;
  }
  if (!sitrep.open) return;
  document.querySelector("#sitrep-summary").textContent =
    `Round ${info.round} / ${info.friendlyOnMap} friendly / ${info.enemiesVisible} visible enemies / ${info.contactsLost} lost contacts`;
  const body = document.querySelector("#sitrep-body");
  const scroll = body.scrollTop;
  body.replaceChildren();
  for (const [title, lines] of [["Battlefield trends", info.trends], ["Recent changes", info.events], ["Friendly units", info.friendly],
    ["Visible enemies", info.enemy], ["Last known positions", info.lastKnown]]) {
    if (!lines.length) continue;
    const heading = document.createElement("h3");
    heading.textContent = title;
    body.append(heading);
    for (const line of lines) {
      const row = document.createElement("p");
      row.textContent = line;
      body.append(row);
    }
  }
  if (!body.childElementCount) body.textContent = "No units observed yet.";
  body.scrollTop = scroll;
}
sitrepButton.addEventListener("click", () => {
  sitrep.showModal();
  renderSitrep();
});

function render() {
  renderSitrep();
  const snapshot = state.snapshot;
  const nextDraftKey = mapOrderKey(state);
  if (mapDraftKey !== nextDraftKey) {
    if (mapDraftKey) document.querySelector("#pre-orders").close();
    mapDraft = [];
    mapDraftKey = nextDraftKey;
  }
  const width = snapshot.width * 0.75 + 0.25;
  const height = snapshot.height + 0.5;
  const ratio = width / (height * Math.sqrt(3) / 2);
  mapViewport.parentElement.style.setProperty("--board-ratio", ratio);
  const nextMap = state.gameId + ":" + snapshot.width + ":" + snapshot.height;
  const changedMap = nextMap !== mapKey;
  if (changedMap) {
    mapKey = nextMap;
    for (const hex of hexes.values()) hex.remove();
    hexes.clear();
    for (const [id, sprite] of sprites) {
      cancelSpriteTravel(id);
      sprite.remove();
    }
    sprites.clear();
    renderedUnits.clear();
    mapZoom = 1;
    const large = snapshot.width > 12;
    mapViewport.parentElement.classList.toggle("large-map", large);
    mapControls.hidden = false;
    updateMapSize();
  }
  showTerrainArt(state.terrainArt, changedMap);
  if (hexes.size === 0) {
    for (let x = 0; x < snapshot.width; x++) {
      for (let y = 0; y < snapshot.height; y++) {
        const hex = document.createElement("button");
        hex.type = "button";
        hex.className = (x + y) % 2 ? "hex alt" : "hex";
        const tile = snapshot.terrain?.[x * snapshot.height + y];
        const description = tile && (tile.terrain !== "clear" || tile.elevation !== 0)
          ? ", " + tile.terrain + ", level " + tile.elevation : "";
        hex.setAttribute("aria-label", "Hex " + label(x, y) + description);
        hex.title = label(x, y) + description;
        if (tile) hex.classList.add("terrain-" + tile.terrain);
        const woods = ["", "light", "heavy", "ultra"][tile?.woods ?? (tile?.terrain === "woods" ? 1 : 0)];
        if (woods) hex.classList.add("woods-" + woods);
        hex.dataset.x = x;
        hex.dataset.y = y;
        const coordinate = document.createElement("span");
        coordinate.textContent = label(x, y);
        hex.append(coordinate);
        if (tile?.elevation) {
          const elevation = document.createElement("span");
          elevation.className = "hex-elevation";
          elevation.setAttribute("aria-hidden", "true");
          elevation.textContent = "L" + tile.elevation;
          hex.append(elevation);
        }
        const [left, top] = layout(x, y, width, height);
        hex.style.cssText = "left:" + left + "%;top:" + top + "%;width:" + 99 / width +
          "%;height:" + 98 / height + "%;transform:translate(-50%,-50%)";
        hex.addEventListener("click", () => pickHex(x, y));
        hexes.set(key(x, y), hex);
        board.append(hex);
      }
    }
  }
  if (changedMap && !mapControls.hidden) recenterMap();

  const active = snapshot.units.find(unit => unit.id === selected);
  const fullSheets = designationMode ? fullArtillerySheets() : null;
  const legalDesignations = new Set(designationMode
    ? state.artillery.legalHexes.filter(hex => !fullSheets.has(artillerySheet(hex))).map(hex => hex.x + "," + hex.y) : []);
  const activeAir = activeAirInventory(state);
  const airTargets = new Set(airTargeting ? activeAir?.targets : []);
  const airStructures = new Set(airTargeting ? activeAir?.structures.map(hex => key(hex.x, hex.y)) : []);
  const deploying = (snapshot.deployments ?? []).find(unit => unit.id === selected);
  const zone = new Set(drawer === "deployment" ? (deploying?.zone ?? []).map(hex => key(hex.x, hex.y)) : []);
  const arcs = new Map(drawer === "weapons" && active?.fireable
    ? (turretPreviewArcs ?? active.arcs ?? []).map(hex => [key(hex.x, hex.y), hex]) : []);
  const route = new Set((moveDraft?.route ?? []).map(hex => key(hex.x, hex.y)));
  const contacts = new Set((snapshot.sensorContacts ?? []).map(hex => key(hex.x, hex.y)));
  const popups = new Set([...(state.popupContacts ?? []), ...(state.popups ?? []).filter(popup => popup.underground && popup.hex)
    .map(popup => popup.hex)].map(hex => key(hex.x, hex.y)));
  const trailers = new Set(state.snapshot.units.filter(unit => unit.trailer).map(unit => key(unit.trailer.x, unit.trailer.y)));
  const minesAt = new Set([...(state.detectedMinefields ?? []),
    ...(state.minefields ?? []).filter(mine => mine.remaining > 0 && mine.knownHex).map(mine => mine.knownHex)]
    .map(hex => key(hex.x, hex.y)));
  const enemiesAt = new Set(snapshot.units.filter(unit => !unit.friendly).map(unit => key(unit.x, unit.y)));
  const targetedUnit = snapshot.units.find(unit => unit.id === target);
  for (const [coordinate, hex] of hexes) {
    const [x, y] = coordinate.split(",").map(Number);
    const unit = snapshot.units.find(unit => unit.x === x && unit.y === y);
    const hasContact = !unit && contacts.has(coordinate);
    const hasMine = minesAt.has(coordinate);
    if (hex.classList.contains("sensor-contact") !== hasContact || hex.classList.contains("known-minefield") !== hasMine) {
      hex.classList.toggle("sensor-contact", hasContact);
      hex.classList.toggle("known-minefield", hasMine);
      hex.setAttribute("aria-label", "Hex " + hex.title + (hasContact ? ", sensor contact" : "")
        + (hasMine ? ", known minefield" : ""));
    }
    const isDestination = (destination?.x === x && destination?.y === y) ||
      (moveDraft?.x === x && moveDraft?.y === y);
    const isTarget = targetedUnit?.x === x && targetedUnit?.y === y;
    const placement = deploymentDraft?.x === x && deploymentDraft?.y === y;
    const smoke = snapshot.terrain?.[x * snapshot.height + y]?.smoke ?? 0;
    hex.classList.toggle("mission-objective", containsHex(snapshot.objectives ?? [], x, y) || containsHex(mapDraft, x, y)
      || (snapshot.phase === "VICTORY_SETUP" && objectiveGame === state.gameId && objectiveDraft.has(x + "," + y)));
    hex.classList.toggle("light-smoke", smoke === 1);
    hex.classList.toggle("heavy-smoke", smoke >= 2);
    hex.classList.toggle("selected", isDestination || isTarget || placement);
    const showDesignation = strafeTargeting && containsHex(strafeDraft, x, y) || airStructures.has(coordinate) || airTargets.has(unit?.id) || designationMode && designationHexes.has(coordinate)
      || strikeTargeting && containsHex(state.artillery.designated, x, y)
      || targetingAssetArtillery != null && state.assetArtillery?.find(gun => gun.unit === targetingAssetArtillery.unit && gun.structure === targetingAssetArtillery.structure)
        ?.legal.some(target => target.x === x && target.y === y);
    hex.classList.toggle("strike-designated", showDesignation);
    hex.classList.toggle("strike-eligible", designationMode && legalDesignations.has(coordinate));
    hex.classList.toggle("deployment-zone", zone.has(coordinate));
    hex.classList.toggle("movement-route", route.has(coordinate));
    hex.classList.toggle("touch-trace-endpoint", drawer === "movement" && moveDraft?.x === x
      && moveDraft.y === y && mapPan.getAttribute("aria-pressed") !== "true");
    const arc = arcs.get(coordinate);
    const showArc = Boolean(arc && (armed.size
      ? arc.weapons.some(weapon => armed.has(weapon))
      : arc.front || arc.weapons.length));
    hex.classList.toggle("arc-front", showArc && arc.front);
    hex.classList.toggle("arc-extension", showArc && !arc.front);
    const inReach = drawer === "physical" && active?.physical && adjacent(active, x, y);
    hex.classList.toggle("physical-reach", Boolean(inReach));
    hex.classList.toggle("targetable", Boolean((showArc || inReach) && enemiesAt.has(coordinate)));
    hex.classList.toggle("reachable", Boolean(drawer !== "movement" && active?.movable && adjacent(active, x, y)
      && !snapshot.units.some(unit => unit.x === x && unit.y === y)));
  }
  for (const [id, sprite] of sprites) {
    if (!snapshot.units.some(unit => unit.id === id)) {
      sprite.remove();
      sprites.delete(id);
      renderedUnits.delete(id);
      cancelSpriteTravel(id);
    }
  }
  const stacks = new Map();
  for (const unit of snapshot.units) {
    const location = key(unit.x, unit.y);
    const occupants = stacks.get(location) ?? [];
    occupants.push(unit.id);
    stacks.set(location, occupants);
  }
  for (const unit of snapshot.units) {
    let sprite = sprites.get(unit.id);
    if (!sprite) {
      sprite = document.createElement("div");
      sprite.className = "unit";
      sprite.style.width = 70 / width + "%";
      if (unit.support && !unit.sprite) {
        const marker = document.createElement("span");
        marker.className = "support-map-marker";
        marker.textContent = "^";
        marker.setAttribute("aria-hidden", "true");
        sprite.append(marker);
      } else {
        const image = document.createElement("img");
        image.src = unit.sprite ?? "/wolverine.png";
        image.alt = "";
        sprite.append(image);
      }
      board.append(sprite);
      sprites.set(unit.id, sprite);
    }
    const [left, top] = layout(unit.x, unit.y, width, height);
    const stack = stacks.get(key(unit.x, unit.y));
    const index = stack.indexOf(unit.id);
    const separation = stack.length > 1 ? 26 / (stack.length - 1) / width : 0;
    const spriteLeft = left + (index - (stack.length - 1) / 2) * separation;
    const previous = renderedUnits.get(unit.id);
    const route = state.unitTravel?.[unit.id];
    if (previous && (previous.x !== unit.x || previous.y !== unit.y || previous.facing !== unit.facing)) {
      cancelSpriteTravel(unit.id);
    }
    sprite.style.left = spriteLeft + "%";
    sprite.style.top = top + "%";
    sprite.firstChild.style.rotate = unit.facing * 60 + "deg";
    animateUnit(sprite, unit, previous, route, width, height, spriteLeft, top);
    renderedUnits.set(unit.id, { x: unit.x, y: unit.y, facing: unit.facing,
      left: spriteLeft, top, sequence: route?.sequence ?? previous?.sequence });
    sprite.classList.toggle("selected", selected === unit.id || target === unit.id);
    if (!sprite.querySelector(".unit-plate")) {
      const plate = document.createElement("i");
      plate.className = "unit-plate";
      sprite.append(plate);
    }
    sprite.dataset.caption = unitName(unit);
    sprite.classList.toggle("opponent", !unit.friendly);
    sprite.classList.toggle("movement-done", state.asyncReports && snapshot.phase === "MOVEMENT" && unit.moved);
    sprite.classList.toggle("inspected", drawer === "status" && selected === unit.id);
  }
  renderFiringLines(snapshot.units, width, height);
  tacticalHud.route(active, width, height);
  radar.refresh();
  const position = drawer === "deployment" && deploymentDraft?.x !== undefined ? deploymentDraft :
    drawer === "movement" && (active?.movable || active?.canPlan) && movePreview?.canCommit ? { ...moveDraft, facing: movePreview.facing } : null;
  facingMarker.hidden = !position;
  if (position) {
    const [left, top] = layout(position.x, position.y, width, height);
    facingMarker.style.left = left + "%";
    facingMarker.style.top = top + "%";
    facingMarker.style.setProperty("--preview-facing", position.facing * 60 + "deg");
  }
  const unitKey = JSON.stringify([snapshot.phase, snapshot.units, snapshot.deployments, selected, target, Boolean((pending && !moveWaitingForTurn()) || sending || deploymentPending)]);
  if (controls.dataset.units !== unitKey) {
    controls.dataset.units = unitKey;
    const onBoard = snapshot.units.map(unit => {
      const button = document.createElement("button");
      button.type = "button";
      button.dataset.unitId = unit.id;
      button.textContent = unitName(unit) + " · " + label(unit.x, unit.y) +
        (snapshot.phase === "MOVEMENT" && unit.friendly
          ? unit.moved ? " · Done" : unit.movable ? " · Your turn" : " · Waiting" : "");
      button.setAttribute("aria-pressed", String(selected === unit.id || target === unit.id));
      button.disabled = Boolean((pending && !moveWaitingForTurn()) || sending || deploymentPending);
      if (unit.sprite) {
        const thumbnail = new Image();
        thumbnail.src = unit.sprite;
        thumbnail.alt = "";
        button.prepend(thumbnail);
      }
      button.title = "Unit " + unit.id;
      const id = document.createElement("small");
      id.textContent = "#" + unit.id;
      button.append(id);
      button.addEventListener("click", () => {
        if (selected === unit.id && drawer === "movement") return;
        if (drawer === "deployment" || drawer === "movement") resetDrawer();
        pickHex(unit.x, unit.y, unit.id);
      });
      return button;
    });
    const offBoard = (snapshot.deployments ?? []).map(unit => {
      const button = document.createElement("button");
      button.type = "button";
      button.dataset.unitId = unit.id;
      button.dataset.deployUnit = unit.id;
      button.textContent = unit.name + " · Unit " + unit.id + " · Deploy";
      if (unit.sprite) {
        const thumbnail = new Image();
        thumbnail.src = unit.sprite;
        thumbnail.alt = "";
        button.prepend(thumbnail);
      }
      button.disabled = Boolean(deploymentPending);
      button.setAttribute("aria-pressed", String(selected === unit.id));
      button.addEventListener("click", () => beginDeployment(unit));
      return button;
    });
    controls.replaceChildren(...offBoard, ...onBoard);
  }
  phase.textContent = snapshot.phase === "DEPLOYMENT" && snapshot.round === 0
    ? "Deployment" : "Round " + snapshot.round + " · " + phaseName(snapshot.phase).toLowerCase();
  turn.textContent = snapshot.turn ?? "";
  const botStatus = document.querySelector("#princess-status");
  const bot = state.princess;
  botStatus.hidden = !bot;
  if (bot) botStatus.textContent = bot.calls == null ? bot.status
    : `Princess / ${bot.status} / ${bot.calls} calls / ${bot.reserved} tokens reserved / ${bot.fallbacks} fallbacks`;
  showReaction(snapshot.pointBlank ?? snapshot.decision);
  phasePass.hidden = !snapshot.canPass;
  phasePass.disabled = postingPhase;
  if (objectiveGame !== state.gameId || snapshot.phase !== "VICTORY_SETUP") {
    objectiveGame = state.gameId;
    objectiveDraft.clear();
  }
  phasePass.textContent = snapshot.mapOrders ? "Review orders (" + mapDraft.length + ")" : snapshot.phase === "VICTORY_SETUP" ? "Review objectives (" + objectiveDraft.size + ")" : snapshot.preOrders ? "Phase orders" : snapshot.phase === "PREEND_DECLARATIONS" ? "Pass end-of-round orders" : "Pass phase orders";
  reviewPhase.hidden = !phaseReportForReview();
  const waiting = moveWaitingForTurn();
  cancelQueuedMove.hidden = !waiting;
  renderOrders(active, deploying);
  if (criticalChart.open) updateCriticalChart();
  if (statusAdvanced.open) updateStatusAdvanced();
  status.textContent = message || (waiting ? "Move queued for the unit to take its turn." : pending || sending ? "Waiting for MegaMek…" :
    destination ? "Move to hex " + label(destination.x, destination.y) + "." :
    drawer === "movement" && active && moveDraft ? (previewError || (plottingMove ? "Checking route..." :
      movePreview?.canCommit ? label(active.x, active.y) + " to " + label(moveDraft.x, moveDraft.y) + " / " + movePreview.remaining + " MP remaining"
      : "Trace a route from the selected unit.")) :
    active?.movable ? (active.movement ? "Open MVNT to plot a route or turn in place." : "Choose a neighboring hex.") :
    active?.canPlan ? "Open MVNT to plan and queue a move." :
    deploymentPending ? "Waiting for MegaMek to confirm deployment…" :
    snapshot.phase === "DEPLOYMENT" && snapshot.deployments?.length ?
      (drawer === "deployment" ? "Choose a highlighted hex and set facing." : "Select a unit to deploy.") :
    snapshot.turn && snapshot.turn !== "Your turn" ? "Waiting for the opposing player." :
    snapshot.mapOrders ? snapshot.mapOrders.title + " / Tap a hex to add an order, or review to pass." :
    snapshot.canPass ? "Pass to continue this phase." :
    snapshot.phase === "MOVEMENT" ? "Select a friendly unit to move." :
    snapshot.phase === "FIRING" ? (active?.fireable ? "Open WPNS to choose a weapon." : "Select a friendly unit to fire.") :
    snapshot.phase === "PHYSICAL" ? (active?.physical ? "Open PHYS to choose an attack." : "Select a friendly unit to attack.") :
    state.physicalReport ? "Physical results are available." :
    state.firingReport ? "Firing results are available." : "Waiting for MegaMek to resolve the phase.");
  tacticalHud.render(active, deploying);
}

// A background polling tab must not keep a practice worker indefinitely.
let practiceInput = false;
for (const event of ["pointerdown", "keydown", "wheel"]) {
  document.addEventListener(event, () => { practiceInput = true; }, { capture: true, passive: true });
}

async function poll() {
  try {
    window.ttcStartup?.connectionPending();
    const headers = practiceInput ? { "X-Practice-Input": "1" } : {};
    practiceInput = false;
    const response = await fetch("/api/state" + window.ttcComms.query(), { cache: "no-store", headers });
    if (!response.ok) throw new Error("Waiting for the MegaMek connection.");
    const next = await response.json();
    next.practiceIdle = Number(response.headers.get("X-Practice-Idle"));
    next.practiceActive = response.headers.get("X-Practice-Active") === "1";
    if (next.practiceIdle) next.invitesOnly = true;
    window.ttcComms.update(next.comms);
    window.ttcVictory.updateSurrender(next);
    if (next.victory) {
      radar.close();
      if (sitrep.open) sitrep.close();
      currentReport = undefined;
      if (results.open) results.close();
    }
    if (!window.ttcLauncher.update(next)) {
      tacticalHud.leave();
      if (firePlanDialog.open) firePlanDialog.close("cancel");
      if (gunneryOptions.open) gunneryOptions.close();
      if (criticalChart.open) criticalChart.close();
      if (statusAdvanced.open) statusAdvanced.close();
      if (supportDialog.open) supportDialog.close();
      if (strikeDialog.open) strikeDialog.close();
      window.ttcStartup?.ready();
      return;
    }
    window.ttcStartup?.tacticalPending();
    if (state?.gameId !== next.gameId) {
      pending = undefined;
      selected = undefined;
      destination = undefined;
      message = "";
      shotPending = undefined;
      deploymentPending = undefined;
      resetDrawer();
      seenReports.clear();
      if (results.open) results.close();
    }
    if (state?.gameId === next.gameId && next.artilleryCards && !next.artillery.setupRequired) {
      const selectedCard = next.artilleryCards.find(card => card.slot === state.artillery?.slot);
      if (selectedCard?.canDeclare || !next.artillery.canDeclare && selectedCard) next.artillery = selectedCard;
    }
    if (state?.artillery?.slot !== next.artillery?.slot) {
      designationHexes.clear();
      designationMode = strikeTargeting = false;
    }
    if (state?.snapshot.phase !== next.snapshot.phase || state?.snapshot.round !== next.snapshot.round) {
      message = "";
      if (drawer && (drawer !== "status" || previousDrawer)) resetDrawer();
    }
    if (targetingSpotter != null && (state?.gameId !== next.gameId
      || !next.artillerySpotters?.some(spotter => spotter.unit === targetingSpotter && !spotter.spot))) {
      targetingSpotter = undefined;
    }
    if (targetingAssetArtillery != null && (state?.gameId !== next.gameId
      || !next.assetArtillery?.some(option => option.unit === targetingAssetArtillery.unit && option.structure === targetingAssetArtillery.structure))) targetingAssetArtillery = undefined;
    if (strikeDraft && (strikeDraft.gameId !== next.gameId
      || (strikeDraft.assetArtillery ? !next.assetArtillery?.some(option => option.unit === strikeDraft.unit && option.structure === strikeDraft.structure) : strikeDraftIsSpot ? !next.artillerySpotters?.some(spotter => spotter.unit === strikeDraft.unit && !spotter.spot) : strikeDraftIsMine ? !next.minefield?.setupRequired : strikeDraftIsAir ? !activeAirInventory(next)?.canDeclare : !next.artillery?.canDeclare || next.artillery.slot !== strikeDraft.slot))) {
      strikeDraft = undefined;
      strikeDialog.close();
    }
    if (!next.artillery?.canDeclare || state?.gameId !== next.gameId) strikeTargeting = false;
    if (!activeAirInventory(next)?.canDeclare || state?.gameId !== next.gameId) {
      airTargeting = false;
      hostedAirCard = undefined;
    }
    if (!next.minefield?.setupRequired || state?.gameId !== next.gameId) mineTargeting = false;
    if (!next.strafing?.canDeclare || state?.gameId !== next.gameId) {
      strafeTargeting = false;
      strafeDraft = [];
    }
    if (!next.artillery?.setupRequired || state?.gameId !== next.gameId) {
      designationMode = false;
      designationHexes.clear();
    }
    if (state?.gameId !== next.gameId && sitrep.open) sitrep.close();
    if (state?.gameId !== next.gameId && supportDialog.open) supportDialog.close();
    state = next;
    tacticalHud.connection(next.connected !== false && !next.room?.connectionLost);
    const concealed = deploymentPending && state.popups?.find(unit => unit.unit === deploymentPending.unit && unit.hex);
    if (concealed) {
      deploymentPending = undefined;
      resetDrawer();
      message = concealed.name + " deployed underground at " + label(concealed.hex.x, concealed.hex.y) + ".";
    }
    const placed = deploymentPending && state.snapshot.units.find(unit => unit.id === deploymentPending.unit);
    if (placed) {
      deploymentPending = undefined;
      resetDrawer();
      selected = placed.id;
      message = "Unit " + placed.id + " deployed at " + label(placed.x, placed.y) + " · " + facings[placed.facing] + ".";
      if (!mapControls.hidden) recenterMap();
    }
    if (shotPending && !state.snapshot.units.some(unit => unit.id === shotPending.unit &&
        (shotPending.mode === "physical" ? unit.physical : unit.fireable))) {
      shotPending = undefined;
      resetDrawer();
    }
    const report = reportFor(state.snapshot.phase);
    const reportKey = report && report.round + ":" + report.phase;
    const passiveReport = next.asyncReports && report && report.phase !== "INITIATIVE_REPORT";
    if (report && !passiveReport && !results.open && !results.closest("[inert]") && !seenReports.has(reportKey)) {
      seenReports.add(reportKey);
      openResults(report.phase);
    }
    const receipt = pending && state.actions[pending];
    if (receipt && !["queued", "waiting"].includes(receipt.status)) {
      pending = undefined;
      destination = undefined;
      if (drawer === "movement") resetDrawer();
      message = {
        completed: "Move confirmed by MegaMek.",
        interrupted: receipt.command?.flight ? "Flight ended short of the planned destination." : "A minefield stopped the unit before its destination.",
        canceled: "Queued move canceled.",
        expired: "Queued move expired when the phase ended.",
        rejected: "The queued move could not be used. Review the board and plot again."
      }[receipt.status] ?? "MegaMek did not confirm the destination.";
    }
    render();
    window.ttcStartup?.ready();
  } catch (error) {
    window.ttcStartup?.failed("Connection unavailable. Retrying?");
    tacticalHud.connection(false);
    status.textContent = "Connection unavailable. Reconnecting…";
    confirm.disabled = true;
    phasePass.disabled = true;
    wpns.disabled = true;
    mvnt.disabled = true;
    deployHud.disabled = true;
    phys.disabled = true;
    statusHud.disabled = true;
    for (const button of weaponsContent.querySelectorAll("button")) button.disabled = true;
    weaponsPanel.dataset.view = "";
  } finally {
    setTimeout(poll, 350);
  }
}

confirm.addEventListener("click", () => {
  if (!confirm.disabled) tacticalHud.askMove(state.snapshot.units.find(unit => unit.id === selected),
    drawer === "movement" ? moveDraft : destination);
});

async function submitMove(unit, order) {
  if (pending || sending || selected !== unit) return;
  const id = crypto.randomUUID();
  const gameId = state.gameId;
  sending = true;
  message = "";
  render();
  try {
    const response = await fetch("/api/moves", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId, id, unit, ...order })
    });
    const reply = await response.json();
    if (!response.ok) throw new Error(reply.error);
    if (state.gameId === gameId) pending = id;
  } catch (error) {
    if (state.gameId === gameId) message = error.message;
  } finally {
    sending = false;
    render();
  }
}

const gunneryOptions = document.querySelector("#gunnery-options");
let turretDraft;
let mekFireDraft;
let ammoDraft;
let firingLevelDraft;
let shotSight;
let canIlluminate = false;
let illuminate = false;
let turretPreviewArcs;
let updatingTurret = false;
let savingModes = false;

let previousDrawer;
function resetDrawer() {
  previousDrawer = undefined;
  if (firePlanDialog.open) firePlanDialog.close("cancel");
  firePlan = undefined;
  if (gunneryOptions.open) gunneryOptions.close("cancel");
  drawer = undefined;
  deploymentDraft = undefined;
  moveDraft = undefined;
  movePreview = undefined;
  plottingMove = false;
  movementControlsHidden = false;
  physicalAttack = undefined;
  physicalFacing = undefined;
  turretDraft = undefined;
  mekFireDraft = undefined;
  ammoDraft = undefined;
  firingLevelDraft = undefined;
  shotSight = undefined;
  canIlluminate = illuminate = false;
  turretPreviewArcs = undefined;
  updatingTurret = false;
  target = undefined;
  options = [];
  armed.clear();
  previewError = "";
  previewEpoch++;
}

async function chooseTarget(id, keep) {
  if (shotPending || savingModes) return;
  if (!keep || id !== target) { firePlan = undefined; illuminate = false; }
  canIlluminate = false;
  target = id;
  options = [];
  shotSight = undefined;
  physicalAttack = undefined;
  armed.clear();
  previewError = "";
  const epoch = ++previewEpoch;
  const active = state.snapshot.units.find(unit => unit.id === selected);
  const advanced = drawer === "weapons" && (state.advancedAmmo || active?.vehicleFire || active?.mekFire || active?.firingLevels?.length);
  updatingTurret = Boolean(advanced);
  render();
  try {
    const path = drawer === "physical" ? "/api/physical" : "/api/weapons";
    const response = advanced ? await fetch("/api/vehicle-fire-preview", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId: state.gameId, unit: selected, target, illuminate, turrets: turretDraft, mek: mekFireDraft, ammo: ammoDraft, plan: firePlan, firingLevel: firingLevelDraft })
    }) : await fetch(path + "?unit=" + selected + "&target=" + target
      + (drawer === "physical" && physicalFacing != null ? "&facing=" + physicalFacing : ""));
    const payload = await response.json();
    if (!response.ok) throw new Error(payload.error);
    if (epoch === previewEpoch) {
      options = advanced ? payload.weapons : payload;
      if (keep) for (const weapon of options) {
        if ((firePlan || weapon.available) && keep.has(weapon.id)) armed.add(weapon.id);
      }
      turretPreviewArcs = advanced ? payload.arcs : undefined;
      canIlluminate = advanced && payload.light;
      shotSight = advanced && payload.range != null ? payload.range + " hexes | " + payload.sight : undefined;
    }
  } catch (error) {
    if (epoch === previewEpoch) {
      previewError = error.message;
      turretPreviewArcs = undefined;
    }
  }
  if (epoch === previewEpoch) {
    updatingTurret = false;
    render();
  }
}

function traceHex(x, y) {
  if (!moveDraft || sending || pending || moveDraft.flight) return;
  const next = { x, y };
  if (moveDraft.x === x && moveDraft.y === y) return;
  const unit = state.snapshot.units.find(unit => unit.id === selected);
  const previous = moveDraft.route.at(-2) ?? unit;
  if (moveDraft.route.length && previous.x === x && previous.y === y) {
    undoMoveHex();
  } else if (adjacent(moveDraft, x, y)) {
    plotMovement({ ...next, facing: undefined, route: [...moveDraft.route, next],
      elevation: unit.movement?.roofAccess != null && unit.movement?.altitude == null ? undefined : moveDraft.elevation,
      carefulEntry: false, failEntry: false });
  }
}

function undoMoveHex() {
  const route = moveDraft.route.slice(0, -1);
  const unit = state.snapshot.units.find(unit => unit.id === selected);
  const { x, y } = route.at(-1) ?? unit;
  plotMovement({ x, y, facing: undefined, route, failEntry: false, carefulEntry: false });
}

function minimumMapZoom() {
  const columns = state?.snapshot?.width ?? 0;
  if (columns <= 12) return 0.55;
  // Keep the original zoom-out extent when the phone starts at a larger scale.
  const width = mapViewport.clientWidth;
  return 0.55 * Math.max(width, columns * 38) / Math.max(width, columns * 64);
}

function updateMapSize() {
  const snapshot = state?.snapshot;
  const columns = snapshot?.width ?? 0;
  const viewportWidth = mapViewport.clientWidth;
  const desktop = window.matchMedia("(min-width: 1100px) and (min-height: 650px)").matches;
  const ratio = columns ? (columns * 0.75 + 0.25) / ((snapshot.height + 0.5) * Math.sqrt(3) / 2) : 1;
  const baseWidth = columns > 12 ? Math.max(viewportWidth, columns * 64)
    : desktop ? Math.min(viewportWidth, mapViewport.clientHeight * ratio) : viewportWidth;
  board.style.width = columns ? baseWidth * mapZoom + "px" : "";
  mapViewport.classList.toggle("zoomed-map", mapZoom > 1);
  const hexWidth = board.offsetWidth / (columns * 0.75 + 0.25);
  const labels = window.ttcLauncher.preferences.labels;
  board.classList.toggle("hide-distant-labels", labels === "off" || labels === "auto" && !mapControls.hidden && hexWidth < 42);
  mapIn.disabled = mapZoom >= 2.5;
  mapOut.disabled = mapZoom <= minimumMapZoom();
}

function zoomMap(zoom, x, y) {
  const rect = mapViewport.getBoundingClientRect();
  const offsetX = x === undefined ? mapViewport.clientWidth / 2 : x - rect.left;
  const offsetY = y === undefined ? mapViewport.clientHeight / 2 : y - rect.top;
  const boardRect = board.getBoundingClientRect();
  const anchorX = (rect.left + offsetX - boardRect.left) / boardRect.width;
  const anchorY = (rect.top + offsetY - boardRect.top) / boardRect.height;
  mapZoom = Math.min(2.5, Math.max(minimumMapZoom(), zoom));
  updateMapSize();
  mapViewport.scrollLeft = board.offsetLeft + anchorX * board.offsetWidth - offsetX;
  mapViewport.scrollTop = board.offsetTop + anchorY * board.offsetHeight - offsetY;
}

function recenterMap() {
  const { snapshot } = state;
  const focus = snapshot.units.find(unit => unit.id === selected)
    ?? snapshot.units.find(unit => unit.movable || unit.fireable || unit.physical)
    ?? snapshot.units.find(unit => unit.friendly);
  const zone = !focus || selected == null || !snapshot.units.some(unit => unit.id === selected)
    ? snapshot.deployments?.find(unit => unit.id === selected)?.zone ?? snapshot.deployments?.[0]?.zone : null;
  const [left, top] = zone?.length
    ? layout(zone.reduce((sum, p) => sum + p.x, 0) / zone.length, zone.reduce((sum, p) => sum + p.y, 0) / zone.length,
        snapshot.width * 0.75 + 0.25, snapshot.height + 0.5)
    : focus ? layout(focus.x, focus.y, snapshot.width * 0.75 + 0.25, snapshot.height + 0.5) : [50, 50];
  centerMap(left, top);
}

function centerMap(left, top) {
  mapViewport.scrollLeft = board.offsetLeft + left / 100 * board.offsetWidth - mapViewport.clientWidth / 2;
  mapViewport.scrollTop = board.offsetTop + top / 100 * board.offsetHeight - mapViewport.clientHeight / 2;
}

mapIn.addEventListener("click", () => zoomMap(mapZoom * 1.25));
mapOut.addEventListener("click", () => zoomMap(mapZoom / 1.25));
mapCenter.addEventListener("click", recenterMap);
mapPan.addEventListener("click", () => {
  mapPan.setAttribute("aria-pressed", String(mapPan.getAttribute("aria-pressed") !== "true"));
  render();
});
let lastViewport;
new ResizeObserver(() => {
  if (!mapViewport.clientWidth || !board.offsetWidth) return;
  const center = lastViewport && lastViewport.map === mapKey
    ? [(mapViewport.scrollLeft + lastViewport.width / 2 - lastViewport.left) * 100 / board.offsetWidth,
       (mapViewport.scrollTop + lastViewport.height / 2 - lastViewport.top) * 100 / board.offsetHeight] : null;
  updateMapSize();
  if (center) centerMap(...center);
  lastViewport = { map: mapKey, width: mapViewport.clientWidth, height: mapViewport.clientHeight,
    left: board.offsetLeft, top: board.offsetTop };
}).observe(mapViewport);
mapViewport.addEventListener("wheel", event => {
  if (mapControls.hidden) return;
  event.preventDefault();
  zoomMap(mapZoom * Math.exp(-event.deltaY * (event.deltaMode ? 0.035 : 0.002)), event.clientX, event.clientY);
}, { passive: false });

function pinchDetails() {
  const [first, second] = mapPointers.values();
  return {
    distance: Math.hypot(first.x - second.x, first.y - second.y),
    x: (first.x + second.x) / 2,
    y: (first.y + second.y) / 2
  };
}

function traceAt(x, y) {
  const hex = document.elementFromPoint(x, y)?.closest(".hex");
  if (hex && board.contains(hex)) traceHex(Number(hex.dataset.x), Number(hex.dataset.y));
}

function slideMapEdge() {
  if (!window.ttcLauncher.preferences.edgeSlide || mapGesture?.mode !== "trace" || !mapPointers.size || !suppressMapClick
      || mapControls.hidden || drawer !== "movement") {
    edgeFrame = undefined;
    return;
  }
  const { x, y } = mapPointers.values().next().value;
  const rect = mapViewport.getBoundingClientRect();
  const right = rect.left + mapViewport.clientWidth;
  const bottom = rect.top + mapViewport.clientHeight;
  const speed = (value, low, high) => Math.max(-12, Math.min(12,
    (Math.max(0, value - high + 42) - Math.max(0, low + 42 - value)) / 4));
  const left = mapViewport.scrollLeft;
  const top = mapViewport.scrollTop;
  mapViewport.scrollLeft += speed(x, rect.left, right);
  mapViewport.scrollTop += speed(y, rect.top, bottom);
  if (left !== mapViewport.scrollLeft || top !== mapViewport.scrollTop) {
    traceAt(Math.min(right - 2, Math.max(rect.left + 2, x)),
      Math.min(bottom - 2, Math.max(rect.top + 2, y)));
  }
  edgeFrame = requestAnimationFrame(slideMapEdge);
}

function captureMapPointer(pointerId) {
  // A browser can cancel a touch while capture is being transferred.
  try {
    mapViewport.setPointerCapture(pointerId);
  } catch (error) {
    if (error.name !== "NotFoundError") throw error;
  }
}

function startMapGesture(event) {
  if ((event.pointerType !== "touch" && event.button !== 0) || mapControls.hidden) return;
  const hex = event.target.closest(".hex");
  if (!mapPointers.size) {
    suppressMapClick = false;
    // On touch, drag from the route endpoint to extend it. Drag elsewhere to pan.
    const atRouteEnd = hex && moveDraft?.x === Number(hex.dataset.x) && moveDraft?.y === Number(hex.dataset.y);
    const startRoute = !drawer && hex && state.snapshot.units.some(unit => unit.id === selected
      && unit.movement && (unit.movable || unit.canPlan) && unit.x === +hex.dataset.x && unit.y === +hex.dataset.y);
    const trace = (startRoute || drawer === "movement" && atRouteEnd) && !sending && !pending
      && !event.shiftKey && mapPan.getAttribute("aria-pressed") !== "true";
    mapGesture = { mode: trace ? "trace" : "pan", startRoute, original: moveDraft, hex, x: event.clientX, y: event.clientY };
  }
  if (mapPointers.size >= 2) return;
  mapPointers.set(event.pointerId, { x: event.clientX, y: event.clientY });
  if (mapPointers.size === 2) {
    cancelMapTrace();
    mapGesture = { mode: "pinch", ...pinchDetails() };
    suppressMapClick = true;
    if (!event.directTouch) {
      for (const pointer of mapPointers.keys()) captureMapPointer(pointer);
    }
  }
}

function moveMapGesture(event) {
  const previous = mapPointers.get(event.pointerId);
  if (!previous || !mapGesture) return;
  const { clientX: x, clientY: y } = event;
  mapPointers.set(event.pointerId, { x, y });
  if (mapGesture.mode === "pinch") {
    const pinch = pinchDetails();
    mapViewport.scrollLeft += mapGesture.x - pinch.x;
    mapViewport.scrollTop += mapGesture.y - pinch.y;
    if (mapGesture.distance && pinch.distance) zoomMap(mapZoom * pinch.distance / mapGesture.distance, pinch.x, pinch.y);
    mapGesture = { mode: "pinch", ...pinch };
    return;
  }
  if (!suppressMapClick) {
    if (Math.hypot(x - mapGesture.x, y - mapGesture.y) < 6) return;
    suppressMapClick = true;
    if (!event.directTouch) captureMapPointer(event.pointerId);
    if (mapGesture.mode === "trace") {
      const { hex } = mapGesture;
      if (mapGesture.startRoute) {
        toggleDrawer("movement");
        movementControlsHidden = true;
        render();
      }
      traceHex(Number(hex.dataset.x), Number(hex.dataset.y));
      if (edgeFrame === undefined) edgeFrame = requestAnimationFrame(slideMapEdge);
    }
  }
  if (mapGesture.mode === "trace") traceAt(x, y);
  else {
    mapViewport.scrollLeft += previous.x - x;
    mapViewport.scrollTop += previous.y - y;
  }
}

function cancelMapTrace() {
  if (mapGesture?.mode !== "trace" || !suppressMapClick || drawer !== "movement") return;
  if (mapGesture.startRoute) {
    resetDrawer();
    render();
  } else if (mapGesture.original && moveDraft !== mapGesture.original) {
    moveDraft = mapGesture.original;
    plotMovement({});
  }
}

function endMapGesture(pointerId) {
  if (!mapPointers.delete(pointerId)) return;
  const remaining = mapPointers.values().next().value;
  mapGesture = remaining ? { mode: "pan", ...remaining } : undefined;
}

let directTouchActive = false;
const touchPointerIds = new Set();
mapViewport.addEventListener("pointerdown", event => {
  if (event.pointerType === "touch") {
    if (directTouchActive) return;
    touchPointerIds.add(event.pointerId);
  }
  startMapGesture(event);
});
mapViewport.addEventListener("pointermove", event => {
  moveMapGesture(event);
});
for (const type of ["pointerup", "pointercancel", "lostpointercapture"]) {
  window.addEventListener(type, event => {
    if (type === "lostpointercapture" && event.target !== mapViewport) return;
    if (type === "pointercancel" && mapPointers.has(event.pointerId)) cancelMapTrace();
    touchPointerIds.delete(event.pointerId);
    endMapGesture(event.pointerId);
  });
}

function mapTouchInput(touch) {
  return {
    pointerId: "touch-" + touch.identifier,
    pointerType: "touch",
    directTouch: true,
    target: touch.target,
    clientX: touch.clientX,
    clientY: touch.clientY,
    button: 0
  };
}

mapViewport.addEventListener("touchstart", event => {
  if (!directTouchActive) {
    // Some browsers dispatch Pointer Events first, then Touch Events for the same fingers.
    for (const pointerId of touchPointerIds) endMapGesture(pointerId);
    touchPointerIds.clear();
    directTouchActive = true;
  }
  for (const touch of event.changedTouches) startMapGesture(mapTouchInput(touch));
  if (mapPointers.size > 1 && event.cancelable) event.preventDefault();
}, { passive: false });
mapViewport.addEventListener("touchmove", event => {
  for (const touch of event.changedTouches) moveMapGesture(mapTouchInput(touch));
  if (mapPointers.size && suppressMapClick && event.cancelable) event.preventDefault();
}, { passive: false });
for (const type of ["touchend", "touchcancel"]) {
  mapViewport.addEventListener(type, event => {
    if (type === "touchcancel") cancelMapTrace();
    for (const touch of event.changedTouches) endMapGesture(mapTouchInput(touch).pointerId);
    if (!mapPointers.size) directTouchActive = false;
  });
}
mapViewport.addEventListener("click", event => {
  if (mapPan.getAttribute("aria-pressed") === "true" || (suppressMapClick && event.detail > 0)) {
    suppressMapClick = false;
    event.stopPropagation();
  }
}, true);

async function plotMovement(change) {
  if (!moveDraft || sending || pending) return;
  const previousDraft = moveDraft;
  if (["route", "facing", "mode", "posture", "elevation", "climb", "transport", "convertTo"].some(key => key in change)) {
    moveDraft = { ...moveDraft, impactTarget: undefined, maneuver: undefined, handling: undefined };
  }
  const previousPreview = movePreview;
  moveDraft = { ...moveDraft, ...change };
  movePreview = undefined;
  plottingMove = true;
  previewError = "";
  const epoch = ++previewEpoch;
  render();
  try {
    const response = await fetch("/api/move-preview", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId: state.gameId, unit: selected, ...moveDraft })
    });
    const preview = await response.json();
    if (!response.ok) throw new Error(preview.error);
    if (epoch === previewEpoch) {
      movePreview = preview;
      if (moveDraft.torsoOffset && !preview.torsoOffsets?.includes(moveDraft.torsoOffset)) {
        moveDraft = { ...moveDraft, torsoOffset: undefined };
      }
      if (moveDraft.flight) {
        const origin = state.snapshot.units.find(u => u.id === selected);
        const { x, y } = preview.route.at(-1) ?? origin;
        moveDraft = { ...moveDraft, x, y, route: preview.route, standStill: !moveDraft.flight.length && preview.canCommit };
      }
    }
  } catch (error) {
    if (epoch === previewEpoch) {
      if (previousDraft.flight && previousPreview) { moveDraft = previousDraft; movePreview = previousPreview; }
      previewError = error.message;
    }
  } finally {
    if (epoch === previewEpoch) {
      plottingMove = false;
      render();
    }
  }
}

function confirmStandStill(unit) {
  const dialog = document.querySelector("#stand-still-dialog");
  const torsoOffset = moveDraft?.torsoOffset;
  document.querySelector("#stand-still-message").textContent = torsoOffset
    ? "Stay in this hex with legs facing " + facings[unit.facing] + " and plan a torso twist to "
      + facings[(unit.facing + torsoOffset + 6) % 6] + " for attack declaration?"
    : "Your unit will stay in its current hex and facing. Are you sure?";
  const { gameId, snapshot: { round } } = state;
  dialog.returnValue = "";
  dialog.showModal();
  dialog.addEventListener("close", () => {
    if (dialog.returnValue !== "confirm" || state.gameId !== gameId || state.snapshot.round !== round) return;
    const current = state.snapshot.units.find(candidate => candidate.id === unit.id && candidate.movable);
    if (current) submitMove(current.id, { x: current.x, y: current.y, standStill: true, torsoOffset });
  }, { once: true });
}

function maneuverLabel(action, unit) {
  return ({ SHUTDOWN: "Shut down", STARTUP: unit.crew?.some(person => person.condition === "Abandonment pending") ? "Start up (cancel abandonment)" : "Start up", FLEE: "Withdraw from battle",
    EJECT: unit.movement.vehicle ? "Abandon vehicle" : "Eject pilot", ABANDON: "Begin abandonment",
    CLEAR_RUBBLE: "Clear rubble", HULL_DOWN: "Hull down", EVADE: "Evade", SEARCHLIGHT: "Toggle searchlight",
    CHAFF: "Release chaff", BOOTLEGGER: "Bootlegger turn",
    ELEVATOR_ASCEND: "Ride elevator up", ELEVATOR_DESCEND: "Ride elevator down",
    SHAKE_OFF_SWARMERS: "Shake off swarmers", FORTIFY: "Fortify", TAKE_COVER: "Take cover",
    DIG_IN: "Dig in", HIT_THE_DECK: "Hit the deck" })[action] ?? action;
}

const flightLabels = { FORWARDS: "Forward", TURN_LEFT: "Left", TURN_RIGHT: "Right", UP: "Climb", DOWN: "Descend",
  ACC: "Accelerate", DEC: "Decelerate", ACCELERATION: "Accelerate next turn", DECELERATION: "Decelerate next turn",
  TAKEOFF: "Take off", VERTICAL_TAKE_OFF: "Vertical takeoff", LAND: "Land", VERTICAL_LAND: "Vertical landing",
  HOVER: "Hover", RETURN: "Fly off and return", OFF: "Leave battle", EJECT: "Eject" };

function renderFlight(unit) {
  const status = movePreview?.flight ?? unit.movement.flight;
  const draft = moveDraft;
  const locked = sending || pending || plottingMove;
  const detail = document.createElement("p");
  detail.setAttribute("role", "status");
  detail.textContent = (previewError ? previewError + " | " : "") + (status.space ? "Space" : "Altitude " + status.altitude) + " | Velocity " +
    status.velocity + " (" + status.remaining + " left) | Fuel " + status.fuel + " | Thrust " +
    (movePreview?.used ?? 0) + "/" + unit.movement.run + " | " + facings[movePreview?.facing ?? unit.facing];
  const actions = document.createElement("div");
  actions.className = "movement-actions";
  function control(name, click, disabled) {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = name;
    button.disabled = Boolean(locked || disabled);
    button.onclick = click;
    actions.append(button);
  }
  for (const action of status.choices) control(flightLabels[action] ?? action,
    () => plotMovement({ flight: [...draft.flight, action], standStill: false }));
  if (status.bays?.length) {
    const bays = document.createElement("fieldset");
    const picked = new Set();
    const launch = document.createElement("button");
    launch.type = "button";
    launch.textContent = "Release selected craft";
    launch.disabled = true;
    launch.onclick = () => plotMovement({ flight: [...draft.flight, [...picked].join(",")], standStill: false });
    for (const choice of status.bays) {
      if (!choice.code.startsWith("LAUNCH/") && !choice.code.startsWith("UNDOCK/")) {
        control(choice.name, () => plotMovement({ flight: [...draft.flight, choice.code], standStill: false }));
        continue;
      }
      const row = document.createElement("label");
      const checkbox = document.createElement("input");
      checkbox.type = "checkbox";
      checkbox.disabled = Boolean(locked);
      checkbox.onchange = () => {
        if (checkbox.checked) picked.add(choice.code); else picked.delete(choice.code);
        launch.disabled = !picked.size;
      };
      row.append(checkbox, choice.name);
      bays.append(row);
    }
    if (bays.childElementCount) { bays.append(launch); actions.append(bays); }
  }
  if (status.maneuvers?.length) {
    const choice = document.createElement("select");
    choice.setAttribute("aria-label", "Flight maneuver");
    choice.add(new Option("Maneuver", ""));
    for (const option of status.maneuvers) {
      const headings = option.facing ? facings : [""];
      headings.forEach((name, i) => choice.add(new Option(option.name + (name ? " to " + name : ""), "MAN/" + option.id + "/" + i)));
    }
    choice.disabled = Boolean(locked);
    choice.onchange = () => {
      if (choice.value) plotMovement({ flight: [...draft.flight, choice.value], standStill: false });
    };
    actions.append(choice);
  }
  if (!draft.flight.length && unit.conversion?.forms.length) {
    for (const form of unit.conversion.forms) control("Convert to " + form.name,
      () => plotMovement({ flight: undefined, mode: "AUTO", standStill: false, convertTo: form.id }));
  }
  control("Undo", () => plotMovement({ flight: draft.flight.slice(0, -1), standStill: false }), !draft.flight.length);
  control("Reset", () => plotMovement({ flight: [], standStill: false }), !draft.flight.length);
  control(unit.movable ? "Commit flight" : "Queue flight", () => tacticalHud.askMove(unit, draft), !movePreview?.canCommit);
  weaponsContent.replaceChildren(detail, actions);
}

function renderMovement(unit) {
  if (moveDraft.flight) return renderFlight(unit);
  const busy = Boolean(sending || pending);
  const hint = document.createElement("p");
  hint.setAttribute("role", "status");
  hint.textContent = busy ? "Waiting for MegaMek…" : previewError ||
    (!plottingMove && moveDraft.mode === "LATERAL" ? "Trace adjacent hexes to shift without turning. Use the turn buttons to change final facing."
      : plottingMove ? "Checking route…" : "Tap adjacent hexes or drag from the route endpoint.");

  const modes = document.createElement("div");
  modes.className = "movement-controls";
  const movementType = movePreview?.movementType.replace(/^MOVE_/, "").toLowerCase();
  const autoRun = moveDraft.mode === "AUTO" && movementType === "run";
  const highlightedMode = autoRun ? "RUN" : moveDraft.mode;
  const walkName = unit.support ? "Move" : unit.movement.vehicle ? "Cruise" : "Walk";
  const runName = unit.movement.vehicle ? "Flank" : "Run";
  const availableModes = unit.support ? (unit.support.jump ? [["JUMP", "Jump", unit.support.mp]] : [
    ["WALK", "Move", unit.support.mp],
    ...(unit.support.elevation == null && !unit.support.nimble ? [["REVERSE", "Reverse", unit.support.reverseMp]] : [])
  ]) : [
    [state.autoMovement ? "AUTO" : "WALK", walkName + (state.autoMovement ? " (auto)" : ""), unit.movement.walk],
    ["RUN", runName, unit.movement.run],
    ...(unit.movement.swim ? [["SWIM", "Swim", unit.movement.swim]] : []),
    ...(unit.movement.sprint ? [["SPRINT", "Sprint", unit.movement.sprint]] : []),
    ["REVERSE", "Reverse", unit.movement.walk],
    ...(unit.movement.lateral ? [["LATERAL", "Lateral", unit.movement.run]] : []),
    ["JUMP", "Jump", unit.movement.jump]
  ];
  for (const [mode, label, points] of availableModes) {
    const button = document.createElement("button");
    button.type = "button";
    const minimalWalk = unit.movement.minimalGroundMove && (mode === "AUTO" || mode === "WALK");
    button.textContent = mode === "LATERAL" ? label + " \u00b7 " + unit.movement.walk + "/" + points + " MP" : label + " · " + (minimalWalk ? "0*" : points) + " MP";
    if (minimalWalk) button.title = "MegaMek may allow a one-hex ground move";
    button.disabled = (!points && !minimalWalk) || busy || (mode === "JUMP" && Boolean(moveDraft.transport));
    button.setAttribute("aria-pressed", String(highlightedMode === mode));
    button.addEventListener("click", () => plotMovement({ mode, climb: ["JUMP","SWIM"].includes(mode) ? undefined : moveDraft.climb, posture: ["JUMP","SWIM"].includes(mode) ? undefined : moveDraft.posture,
      elevation: mode === "JUMP" ? undefined : moveDraft.elevation, carefulEntry: false, failEntry: false }));
    modes.append(button);
  }

  const facing = moveDraft.facing ?? movePreview?.facing ?? unit.facing;
  const summary = document.createElement("p");
  const modeSummary = moveDraft.mode === "LATERAL" ? "Lateral (" + movementType + ")"
    : moveDraft.mode === "REVERSE" && movementType === "walk" ? "Reverse" : autoRun
    ? "auto-switched to " + runName
    : movementType === "run" ? runName : movementType === "walk" ? walkName : movementType;
  summary.textContent = (movePreview?.torsoOffsets?.length > 1 ? "Legs " : "Facing ") + facings[facing] + (movePreview
    ? " · " + movePreview.used + " MP used · " + movePreview.remaining + " MP remaining" +
      (movePreview.canCommit ? " · " + modeSummary : "") : "");
  if (moveDraft.route.length) {
    const { terrain, height } = state.snapshot;
    const previous = moveDraft.route.at(-2) ?? unit;
    const from = terrain?.[previous.x * height + previous.y]?.elevation;
    const to = terrain?.[moveDraft.x * height + moveDraft.y]?.elevation;
    if (from != null && to != null && from !== to) {
      summary.append(" | " + label(moveDraft.x, moveDraft.y) + " is level " + to +
        " (" + (to > from ? "+" : "") + (to - from) + " elevation)");
    }
  }
  const details = document.createElement("div");
  details.className = "movement-details";
  details.append(summary, hint);
  if (moveDraft.transport) {
    const { action, passenger } = moveDraft.transport;
    const cargo = (action === "LOAD" ? unit.transport?.load : unit.transport?.unload)
      ?.find(option => option.id === passenger);
    const transport = document.createElement("p");
    transport.textContent = (action === "LOAD" ? "Load" : "Unload at destination")
      + (cargo ? " / " + cargo.name : "") + (cargo?.hex ? " at " + label(cargo.hex.x, cargo.hex.y) : "");
    const remove = document.createElement("button");
    remove.type = "button";
    remove.textContent = "Remove transport order";
    remove.disabled = busy;
    remove.addEventListener("click", () => plotMovement({ transport: undefined }));
    details.append(transport);
    const sites = movePreview?.unloadSites ?? [];
    if (sites.some(site => site.direction != null)) {
      const field = document.createElement("label");
      field.textContent = "Dismount hex ";
      const choices = document.createElement("select");
      choices.disabled = busy || plottingMove;
      for (const site of sites) choices.add(new Option(label(site.hex.x, site.hex.y), site.direction));
      if (moveDraft.transport.direction != null) {
        choices.value = moveDraft.transport.direction;
        if (choices.selectedIndex < 0) {
          choices.add(new Option("Choose a hex", "", true, true), 0);
        }
      }
      choices.addEventListener("change", () => {
        if (choices.value !== "") plotMovement({ transport: { ...moveDraft.transport, direction: Number(choices.value) } });
      });
      field.append(choices);
      details.append(field);
    }
    details.append(remove);
  }
  const actions = document.createElement("div");
  actions.className = "movement-actions";
  for (const [caption, turn] of unit.support?.nimble ? [] : [["Turn left", -1], ["Turn right", 1]]) {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = caption;
    button.disabled = busy || (plottingMove && moveDraft.facing === undefined);
    button.addEventListener("click", () => plotMovement({ facing: (facing + turn + 6) % 6 }));
    actions.append(button);
  }
  if (movePreview?.torsoOffsets?.length > 1) {
    const twist = document.createElement("select");
    twist.setAttribute("aria-label", "Torso twist");
    twist.title = "Twist the torso only. No MP cost. Adjust in WPNS or PHYS.";
    if (moveDraft.torsoOffset) summary.append(" | Planned torso " + facings[(movePreview.facing + moveDraft.torsoOffset + 6) % 6] + " (0 MP)");
    for (const offset of movePreview.torsoOffsets) {
      const side = offset ? (offset < 0 ? "left " : "right ") + Math.abs(offset) : "center";
      twist.add(new Option("Torso " + side + " / " + facings[(movePreview.facing + offset + 6) % 6], offset));
    }
    twist.value = moveDraft.torsoOffset ?? 0;
    twist.disabled = busy;
    twist.addEventListener("change", () => {
      moveDraft = { ...moveDraft, torsoOffset: Number(twist.value) || undefined };
      render();
    });
    actions.append(twist);
  }
  const commit = document.createElement("button");
  commit.type = "button";
  commit.className = "commit-plotted-move";
  commit.textContent = unit.movable ? "Commit move" : "Queue move";
  const unloadDirection = moveDraft.transport?.direction;
  const invalidDismount = unloadDirection != null && !movePreview?.unloadSites?.some(site => site.direction === unloadDirection);
  commit.disabled = busy || !movePreview?.canCommit || invalidDismount;
  const draft = moveDraft;
  commit.addEventListener("click", () => {
    if (drawer === "movement" && moveDraft === draft && movePreview?.canCommit) tacticalHud.askMove(unit, draft);
  });
  const undo = document.createElement("button");
  undo.type = "button";
  undo.textContent = "Undo hex";
  undo.disabled = busy || !moveDraft.route.length;
  undo.addEventListener("click", undoMoveHex);
  const standStill = document.createElement("button");
  standStill.type = "button";
  standStill.textContent = moveDraft.torsoOffset ? "Stand still + twist" : "Stand still";
  standStill.disabled = busy || !unit.movable || Boolean(moveDraft.transport);
  standStill.setAttribute("aria-haspopup", "dialog");
  standStill.setAttribute("aria-controls", "stand-still-dialog");
  standStill.addEventListener("click", () => confirmStandStill(unit));
  if (unit.movement.prone != null && moveDraft.mode !== "JUMP") {
    const posture = unit.movement.prone || unit.movement.hullDown ? "GET_UP" : "GO_PRONE";
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = posture === "GET_UP" ? "Get up" : "Go prone";
    button.disabled = busy;
    button.setAttribute("aria-pressed", String(moveDraft.posture === posture));
    button.addEventListener("click", () => plotMovement({
      posture: moveDraft.posture === posture ? undefined : posture
    }));
    actions.append(button);
  }
  if (unit.movement.carefulStand && moveDraft.mode !== "JUMP") {
    const careful = document.createElement("button");
    careful.type = "button";
    careful.textContent = "Careful stand";
    careful.disabled = busy;
    careful.setAttribute("aria-pressed", String(moveDraft.posture === "CAREFUL_STAND"));
    careful.onclick = () => plotMovement({ posture: moveDraft.posture === "CAREFUL_STAND" ? undefined : "CAREFUL_STAND" });
    actions.append(careful);
  }
  if (unit.movement.climb != null && moveDraft.mode !== "JUMP" && moveDraft.convertTo == null) {
    const climb = document.createElement("button");
    const enabled = moveDraft.climb ?? unit.movement.climb;
    climb.type = "button";
    climb.textContent = enabled ? "Climb on" : "Climb off";
    climb.setAttribute("aria-pressed", String(enabled));
    climb.disabled = busy;
    climb.onclick = () => plotMovement({ climb: enabled === unit.movement.climb ? !enabled : undefined });
    actions.append(climb);
  }
  const terrain = state.snapshot.terrain?.[moveDraft.x * state.snapshot.height + moveDraft.y];
  if (unit.movement.prone === false && moveDraft.route.length === 1 && terrain?.terrain === "building"
      && !state.totalWarfare) {
    const careful = document.createElement("button");
    careful.type = "button";
    careful.textContent = "Careful entry";
    careful.disabled = busy;
    careful.setAttribute("aria-pressed", String(Boolean(moveDraft.carefulEntry)));
    careful.addEventListener("click", () => plotMovement({ mode: "RUN", carefulEntry: !moveDraft.carefulEntry, failEntry: false,
      facing: undefined, posture: undefined, elevation: undefined }));
    actions.append(careful);
  }
  if (movePreview?.forcedEntry || moveDraft.failEntry) {
    const deliberate = document.createElement("button");
    deliberate.type = "button";
    deliberate.textContent = "Fail entry roll deliberately";
    deliberate.disabled = busy;
    deliberate.setAttribute("aria-pressed", String(Boolean(moveDraft.failEntry)));
    deliberate.addEventListener("click", () => plotMovement({ failEntry: !moveDraft.failEntry }));
    actions.append(deliberate);
  }
  if (unit.movement.roofAccess != null) {
    const roof = document.createElement("button");
    roof.type = "button";
    roof.textContent = unit.movement.roofAccess ? "Move onto roof" : "Move below roof";
    roof.disabled = busy || Boolean(moveDraft.transport);
    roof.addEventListener("click", () => plotMovement({ x: unit.x, y: unit.y, route: [], facing: undefined,
      mode: "WALK", elevation: unit.movement.roofAccess }));
    actions.append(roof);
  }
  if (unit.movement.altitude != null) {
    const elevation = moveDraft.elevation ?? unit.movement.altitude;
    const altitude = document.createElement("span");
    altitude.textContent = "Height " + elevation;
    actions.append(altitude);
    for (const [change, caption] of [[-1, "Descend"], [1, "Climb"]]) {
      const button = document.createElement("button");
      button.type = "button";
      button.textContent = caption;
      button.disabled = busy || elevation + change < 1;
      button.addEventListener("click", () => plotMovement({ elevation: elevation + change }));
      actions.append(button);
    }
  }
  if (!unit.support && moveDraft.route.length && !moveDraft.transport) {
    const jumping = moveDraft.mode === "JUMP";
    for (const enemy of state.snapshot.units.filter(other => !other.friendly && other.x === moveDraft.x && other.y === moveDraft.y)) {
      if (jumping ? !unit.movement.dfa : !unit.movement.charge || !["WALK", "AUTO", "RUN"].includes(moveDraft.mode)) continue;
      const impact = document.createElement("button");
      const picked = moveDraft.impactTarget === enemy.id;
      impact.type = "button";
      impact.textContent = (jumping ? "DFA " : "Charge ") + unitName(enemy) + " #" + enemy.id
        + (picked && movePreview?.impactRoll ? " / needs " + movePreview.impactRoll + "+" : "");
      impact.setAttribute("aria-pressed", String(picked));
      impact.disabled = busy || plottingMove;
      impact.addEventListener("click", () => plotMovement({ impactTarget: picked ? undefined : enemy.id,
        facing: undefined, posture: undefined, unjam: false, carefulEntry: false, failEntry: false }));
      actions.append(impact);
    }
  }
  if (unit.conversion?.forms.length) {
    const forms = document.createElement("select");
    forms.setAttribute("aria-label", "Convert unit");
    forms.add(new Option("Keep " + unit.conversion.current, ""));
    for (const form of unit.conversion.forms) forms.add(new Option("Convert to " + form.name, form.id));
    forms.value = moveDraft.convertTo ?? "";
    forms.disabled = busy || plottingMove;
    forms.addEventListener("change", () => plotMovement(unit.movement.flight && forms.value === "" ?
      { mode: undefined, convertTo: undefined, flight: [], route: [] } : { climb: undefined, convertTo: forms.value === "" ? undefined : Number(forms.value),
      mode: moveDraft.mode === "JUMP" ? "AUTO" : moveDraft.mode, posture: undefined, unjam: false, elevation: undefined }));
    actions.append(forms);
  }
  if (moveDraft.handling || movePreview?.handling?.length) {
    const select = document.createElement("select");
    select.setAttribute("aria-label", "Movement actions by location");
    select.add(new Option(moveDraft.handling ? "Cancel movement action" : "Movement actions by location", ""));
    const choices = movePreview?.handling ?? [moveDraft.handling];
    choices.forEach((choice, i) => select.add(new Option(choice.label, i)));
    select.value = moveDraft.handling ? "0" : "";
    select.disabled = busy || plottingMove;
    select.onchange = () => plotMovement({ handling: select.value === "" ? undefined : choices[Number(select.value)] });
    actions.append(select);
  }
  if (!moveDraft.handling && (moveDraft.maneuver || movePreview?.maneuvers?.length)) {
    const special = document.createElement("select");
    special.setAttribute("aria-label", "Special movement action");
    special.add(new Option(moveDraft.maneuver ? "Cancel special action" : "Special actions", ""));
    for (const action of movePreview?.maneuvers ?? [moveDraft.maneuver]) {
      special.add(new Option(maneuverLabel(action, unit), action));
    }
    special.value = moveDraft.maneuver ?? "";
    special.disabled = busy || plottingMove;
    special.addEventListener("change", () => plotMovement({ maneuver: special.value || undefined }));
    actions.append(special);
  }
  if (unit.movement.unjam && !moveDraft.maneuver) {
    const clear = document.createElement("button");
    clear.type = "button";
    clear.textContent = "Clear jam";
    clear.setAttribute("aria-pressed", String(Boolean(moveDraft.unjam)));
    clear.disabled = busy || (!moveDraft.unjam && Boolean(moveDraft.transport || moveDraft.mode === "JUMP"));
    clear.addEventListener("click", () => plotMovement({ unjam: !moveDraft.unjam,
      mode: moveDraft.mode === "RUN" ? "WALK" : moveDraft.mode }));
    actions.append(clear);
  }
  actions.append(undo, standStill, commit);
  weaponsContent.replaceChildren(modes, actions, details);
}

function beginDeployment(unit) {
  if (state.artillery?.setupRequired || state.minefield?.setupRequired) {
    strikeHud.click();
    return;
  }
  if (state.artillerySetupPending || state.mineSetupPending) {
    message = "Waiting for support setup before deployment.";
    render();
    return;
  }
  resetDrawer();
  selected = unit.id;
  destination = undefined;
  message = "";
  deploymentDraft = { facing: unit.facing };
  drawer = "deployment";
  render();
  closeWeapons.focus({ preventScroll: true });
}

function renderDeployment(unit) {
  const summary = document.createElement("p");
  summary.textContent = (deploymentDraft.x === undefined ? "Choose a highlighted hex" :
    "Hex " + label(deploymentDraft.x, deploymentDraft.y)) + " · Facing " + facings[deploymentDraft.facing];
  weaponsContent.replaceChildren(summary);
  for (const [caption, delta] of [["Turn left", -1], ["Turn right", 1]]) {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = caption;
    button.disabled = Boolean(deploymentPending) || deploymentDraft.x === undefined;
    button.addEventListener("click", () => {
      deploymentDraft = { ...deploymentDraft, facing: (deploymentDraft.facing + delta + 6) % 6, facingOverride: true };
      render();
    });
    weaponsContent.append(button);
  }
  if (unit.embarkedChoices?.length) {
    const embark = document.createElement("fieldset");
    const legend = document.createElement("legend");
    const passengers = deploymentDraft.passengers ?? [];
    const used = unit.embarkedChoices.filter(choice => passengers.includes(choice.unit))
      .reduce((total, choice) => total + choice.capacity, 0);
    legend.textContent = "Start embarked / " + used + "/" + unit.transportCapacity;
    embark.append(legend);
    for (const choice of unit.embarkedChoices) {
      const label = document.createElement("label");
      const checkbox = document.createElement("input");
      checkbox.type = "checkbox";
      checkbox.checked = passengers.includes(choice.unit);
      checkbox.disabled = Boolean(deploymentPending) || (!checkbox.checked && used + choice.capacity > unit.transportCapacity);
      checkbox.addEventListener("change", () => {
        deploymentDraft = { ...deploymentDraft, passengers: checkbox.checked
          ? [...passengers, choice.unit] : passengers.filter(id => id !== choice.unit) };
        render();
      });
      label.append(checkbox, " " + choice.name);
      embark.append(label);
    }
    weaponsContent.append(embark);
  }
  const commit = document.createElement("button");
  commit.type = "button";
  commit.className = "commit-plotted-move";
  commit.textContent = "Commit deployment";
  commit.disabled = Boolean(deploymentPending) || deploymentDraft.x === undefined;
  commit.addEventListener("click", () => {
    if (drawer === "deployment" && selected === unit.id && deploymentDraft?.x !== undefined) {
      submitDeployment(unit.id, deploymentDraft);
    }
  });
  weaponsContent.append(commit);
  const feedback = document.createElement("p");
  feedback.setAttribute("role", "status");
  feedback.textContent = deploymentPending ? "Waiting for MegaMek to confirm deployment…" : message;
  feedback.hidden = !feedback.textContent;
  weaponsContent.append(feedback);
}

async function submitDeployment(unit, draft) {
  if (deploymentPending) return;
  const bytes = crypto.getRandomValues(new Uint8Array(16));
  bytes[6] = (bytes[6] & 0x0f) | 0x40;
  bytes[8] = (bytes[8] & 0x3f) | 0x80;
  const random = Array.from(bytes, byte => byte.toString(16).padStart(2, "0")).join("");
  const id = random.replace(/^(........)(....)(....)(....)(............)$/, "$1-$2-$3-$4-$5");
  const request = { gameId: state.gameId, id, unit, x: draft.x, y: draft.y, facing: draft.facing,
    passengers: draft.passengers ?? [] };
  deploymentPending = request;
  message = "";
  render();
  try {
    const response = await fetch("/api/deploy", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(request)
    });
    if (!response.ok) throw new Error((await response.json()).error);
    setTimeout(() => {
      if (deploymentPending === request) {
        deploymentPending = undefined;
        message = "MegaMek has not confirmed deployment. Check the hex and retry.";
        render();
      }
    }, 6500);
  } catch (error) {
    if (deploymentPending === request) {
      deploymentPending = undefined;
      message = error.message;
      render();
    }
  }
}

function editFirePlan(unit) {
  const game = state.gameId;
  const primary = target;
  const rows = firePlanDialog.querySelector(".fire-assignments");
  const enemies = state.snapshot.units.filter(other => !other.friendly);
  const selections = [];
  rows.replaceChildren();
  for (const weapon of options) {
    const setting = unit.gunnery?.find(item => item.id === weapon.id);
    const field = document.createElement("fieldset");
    const title = document.createElement("legend");
    title.textContent = [weapon.name, weapon.mount || setting?.location, "#" + weapon.id].filter(Boolean).join(" / ");
    const opponent = document.createElement("select");
    opponent.setAttribute("aria-label", title.textContent + " target");
    opponent.add(new Option("Hold fire", ""));
    for (const enemy of enemies) opponent.add(new Option(unitName(enemy) + " / " + label(enemy.x, enemy.y) + " #" + enemy.id, enemy.id));
    const pick = firePlan?.find(item => item.weapon === weapon.id);
    opponent.value = armed.has(weapon.id) ? String(pick?.target ?? primary) : "";
    const aim = document.createElement("select");
    aim.setAttribute("aria-label", title.textContent + " shot type");
    aim.add(new Option("Standard shot", ""));
    for (const [index, choice] of (weapon.precision ?? []).entries()) {
      aim.add(new Option(choice.label, index));
      if (pick && choice.aim === pick.aim && choice.call === pick.call) aim.value = index;
    }
    function updateAim() {
      aim.hidden = !opponent.value || !weapon.precision?.length || Number(opponent.value) !== weapon.target;
      if (aim.hidden) aim.value = "";
    }
    opponent.addEventListener("change", updateAim);
    updateAim();
    field.append(title, opponent, aim);
    rows.append(field);
    selections.push(() => {
      if (!opponent.value) return null;
      const choice = aim.value === "" ? null : weapon.precision[Number(aim.value)];
      return { weapon: weapon.id, target: Number(opponent.value), aim: choice?.aim ?? null, call: choice?.call ?? null };
    });
  }
  firePlanDialog.returnValue = "";
  firePlanDialog.showModal();
  firePlanDialog.addEventListener("close", () => {
    if (firePlanDialog.returnValue !== "apply" || state.gameId !== game || selected !== unit.id ||
        target !== primary || drawer !== "weapons" || shotPending || updatingTurret) return;
    const picks = selections.map(read => read()).filter(Boolean);
    firePlan = picks.length ? picks : undefined;
    chooseTarget(primary, new Set(picks.map(pick => pick.weapon)));
  }, { once: true });
}

function openGunneryOptions(unit) {
  const gameId = state.gameId;
  const controls = gunneryOptions.querySelector(".vehicle-fire-controls");
  const hull = document.createElement("span");
  hull.textContent = "Hull facing " + facings[unit.facing];
  controls.replaceChildren(hull);

  const mountSelectors = [];
  for (const mount of unit.mekFire?.mounts ?? []) {
    const label = document.createElement("label");
    const select = document.createElement("select");
    ["Front", "Front right", "Rear right", "Rear", "Rear left", "Front left"].forEach((name, offset) => {
      if (mount.full || offset === 0 || offset === 3) select.add(new Option(name, offset));
    });
    select.value = mekFireDraft?.mounts?.[mount.id] ?? mount.facing;
    label.append(mount.location + " mount ", select);
    controls.append(label);
    mountSelectors.push({ mount, select });
  }
  const stance = document.createElement("select");
  if (unit.mekFire) {
    stance.add(new Option("Default facing", ""));
    for (const direction of unit.mekFire.facings) {
      if (direction !== unit.mekFire.facing) stance.add(new Option("Torso " + facings[direction], direction));
    }
    if (unit.mekFire.canFlip) stance.add(new Option("Flip arms", "flip"));
    stance.value = mekFireDraft?.flipArms ? "flip" : mekFireDraft?.facing ?? "";
    const field = document.createElement("label");
    field.append("BattleMech stance ", stance);
    controls.append(field);
  }
  const fields = [];
  for (const [key, label] of [["front", "Front turret"], ["main", unit.vehicleFire?.front ? "Rear turret" : "Turret"]]) {
    const turret = unit.vehicleFire?.[key];
    if (!turret) continue;
    const field = document.createElement("label");
    const facing = document.createElement("select");
    facings.forEach((name, index) => facing.add(new Option(name, index)));
    facing.value = turretDraft?.[key] ?? turret.facing;
    facing.disabled = !turret.adjustable;
    fields.push({ key, facing, original: turret.facing });
    field.append(label + " ", facing);
    controls.append(field);
  }

  const chargeFields = new Map();
  const modeFields = new Map();
  const ammoFields = new Map();
  for (const weapon of unit.gunnery ?? options) {
    if (!weapon.modes && !weapon.ammoChoices?.length && !weapon.capacitor && !weapon.charge) continue;
    const group = document.createElement("fieldset");
    const title = document.createElement("legend");
    title.textContent = [weapon.name, weapon.location || weapon.mount, "#" + weapon.id].filter(Boolean).join(" / ");
    group.append(title);
    function field(label) {
      const row = document.createElement("label");
      const selector = document.createElement("select");
      row.append(label, selector);
      group.append(row);
      return selector;
    }
    if (weapon.ammoChoices?.length) {
      const selector = field("Ammunition");
      const linked = weapon.ammoChoices.find(bin => bin.id === weapon.linked);
      const describe = bin => bin.name + " | " + bin.remaining + " left | #" + bin.id;
      selector.add(new Option(linked ? "Linked: " + describe(linked) : "Automatic", ""));
      for (const bin of weapon.ammoChoices) {
        if (bin !== linked) selector.add(new Option(describe(bin), bin.id));
      }
      const draft = ammoDraft?.[weapon.id];
      selector.value = draft == null || draft === linked?.id ? "" : String(draft);
      if (selector.selectedIndex < 0) selector.value = "";
      const summary = document.createElement("small");
      function describeBin() {
        summary.textContent = selector.selectedOptions[0].textContent;
      }
      selector.addEventListener("change", describeBin);
      selector.parentElement.append(summary);
      describeBin();
      ammoFields.set(weapon.id, selector);
    }
    if (weapon.modes) {
      const selector = field("Firing mode");
      const { current, selected, choices } = weapon.modes;
      if (!choices.some(mode => mode.id === selected)) selector.add(new Option("Keep current mode", selected));
      for (const mode of choices) {
        const timing = mode.id === current ? " (active)" : mode.immediate ? "" : " (next round)";
        selector.add(new Option(mode.name + timing, mode.id));
      }
      selector.value = selected;
      modeFields.set(weapon.id, { selector, selectedMode: selected });
    }
    if (weapon.charge) {
      const selector = field("Charge");
      if (weapon.charge === "CHARGED") {
        selector.add(new Option("Charged", "charged"));
        selector.disabled = true;
      } else {
        selector.add(new Option("Off", "off"));
        selector.add(new Option("Charging", "charging"));
        selector.value = weapon.charge === "CHARGING" ? "charging" : "off";
        chargeFields.set(weapon.id, { selector, initial: selector.value });
      }
    }
    if (weapon.capacitor) {
      const cap = weapon.capacitor;
      const selector = field(cap.name + " / " + cap.current);
      selector.add(new Option("Keep current setting", ""));
      for (const mode of cap.choices) {
        const timing = mode.id === cap.pending ? " (queued)" : mode.immediate ? "" : " (next round)";
        selector.add(new Option(mode.name + timing, mode.id));
      }
      selector.value = cap.pending ?? "";
      selector.disabled = !cap.enabled;
      modeFields.set(cap.id, { selector, selectedMode: cap.pending });
    }
    controls.append(group);
  }

  gunneryOptions.returnValue = "";
  gunneryOptions.showModal();
  gunneryOptions.addEventListener("close", async () => {
    if (gunneryOptions.returnValue !== "apply" || state.gameId !== gameId
        || selected !== unit.id || drawer !== "weapons" || shotPending
        || !state.snapshot.units.some(candidate => candidate.id === unit.id && candidate.fireable)) return;
    const nextDraft = {};
    for (const { key, facing, original } of fields) {
      const value = Number(facing.value);
      if (!facing.disabled && value !== original) nextDraft[key] = value;
    }
    let nextMek = !stance.value ? undefined : stance.value === "flip" ? { flipArms: true } : { facing: Number(stance.value) };
    for (const { mount, select } of mountSelectors) if (Number(select.value) !== mount.facing) {
      nextMek ??= {};
      nextMek.mounts ??= {};
      nextMek.mounts[mount.id] = Number(select.value);
    }
    const nextAmmo = { ...ammoDraft };
    for (const [weapon, selector] of ammoFields) {
      if (selector.value === "") delete nextAmmo[weapon];
      else nextAmmo[weapon] = Number(selector.value);
    }
    const modes = Object.fromEntries(Array.from(modeFields)
      .filter(([, { selector, selectedMode }]) => !selector.disabled && selector.value !== "" && Number(selector.value) !== selectedMode)
      .map(([weapon, { selector }]) => [weapon, Number(selector.value)]));
    const charges = Object.fromEntries(Array.from(chargeFields)
      .filter(([, field]) => field.selector.value !== field.initial)
      .map(([id, field]) => [id, field.selector.value === "charging"]));
    if (Object.keys(modes).length || Object.keys(charges).length) {
      const epoch = ++previewEpoch;
      savingModes = true;
      updatingTurret = true;
      render();
      try {
        const response = await fetch("/api/weapon-modes", {
          method: "POST", headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ gameId, unit: unit.id, modes, charges })
        });
        const payload = await response.json();
        if (!response.ok) throw new Error(payload.error);
      } catch (error) {
        if (epoch === previewEpoch) {
          updatingTurret = false;
          previewError = error.message;
          render();
        }
        return;
      } finally {
        savingModes = false;
      }
      if (epoch !== previewEpoch) return;
    } else if (JSON.stringify(nextDraft) === JSON.stringify(turretDraft ?? {})
        && JSON.stringify(nextMek) === JSON.stringify(mekFireDraft)
        && JSON.stringify(nextAmmo) === JSON.stringify(ammoDraft ?? {})) return;
    turretDraft = fields.length ? nextDraft : undefined;
    mekFireDraft = nextMek;
    ammoDraft = nextAmmo;
    const keep = new Set(armed);
    await chooseTarget(target, keep);
  }, { once: true });
}

function renderOrders(active, deploying) {
  const deployment = drawer === "deployment";
  deployHud.hidden = !deploying || deployment;
  deployHud.disabled = Boolean(deploymentPending || state.artillery?.setupRequired || state.minefield?.setupRequired);
  deployHud.setAttribute("aria-expanded", String(deployment && Boolean(deploying)));
  const incomingStrike = Boolean(state.airCover?.incomingStrike || state.hostedAerospace?.incoming.length);
  strikeHud.hidden = !state.displacement && !state.artillery && !state.airStrike && !state.airCover && !state.hostedAerospace && !state.assetTagPending && !state.assetTag?.length && !state.strafing && !state.minefield && !state.mineClear?.length && !state.assetArtillery?.length && !state.popups?.length && !groundSupport().length;
  strikeHud.textContent = state.displacement ? "Displace vehicle" : incomingStrike ? "Support Assets ? Incoming Strike"
    : state.hostedAerospace?.lockRequired ? "Support Assets ? Declare" : "Support Assets";
  if (supportDialog.open) renderSupportInventory();
  wpns.hidden = !active?.fireable;
  mvnt.hidden = !active?.movement;
  mvnt.disabled = Boolean(sending || pending);
  mvnt.setAttribute("aria-expanded", String(drawer === "movement" && !mvnt.hidden && !movementControlsHidden));
  phys.hidden = !active?.physical;
  statusHud.hidden = !active?.locations?.length && !active?.support;
  wpns.disabled = phys.disabled = statusHud.disabled = Boolean(shotPending);
  wpns.setAttribute("aria-expanded", String(drawer === "weapons" && active?.fireable));
  phys.setAttribute("aria-expanded", String(drawer === "physical" && active?.physical));
  statusHud.setAttribute("aria-expanded", String(drawer === "status" && !statusHud.hidden));
  review.hidden = !state.firingReport;
  reviewPhysical.hidden = !state.physicalReport;
  const physical = drawer === "physical";
  const inspecting = drawer === "status";
  const movement = drawer === "movement";
  const open = Boolean(drawer && (deployment ? deploying : movement ? !mvnt.hidden && !movementControlsHidden : inspecting ? !statusHud.hidden :
    physical ? active?.physical : active?.fireable));
  weaponsPanel.inert = !open;
  weaponsPanel.classList.toggle("open", open);
  weaponsPanel.classList.toggle("movement-overlay", deployment);
  weaponsPanel.classList.toggle("status-drawer", inspecting && open);
  weaponsPanel.classList.toggle("movement-drawer", movement && open);
  mapViewport.parentElement.classList.toggle("movement-drawer-open", movement && open);
  hideMovement.hidden = !movement;
  if (!open) return;
  const defender = state.snapshot.units.find(unit => unit.id === target);
  const view = JSON.stringify([drawer, active, defender, options, [...armed], physicalAttack, physicalFacing, shotPending,
    state.hostedAerospace?.blocksFire, state.assetTagPending,
    previewError, turretDraft, mekFireDraft, ammoDraft, firingLevelDraft, updatingTurret, shotSight, moveDraft, movePreview, plottingMove, sending, pending, deploying,
    deploymentDraft, deploymentPending, deployment ? message : ""]);
  if (weaponsPanel.dataset.view === view) return;
  weaponsPanel.dataset.view = view;
  if (deployment) {
    weaponsTitle.textContent = "Deploy · " + deploying.name + " · Unit " + deploying.id;
    renderDeployment(deploying);
    return;
  }
  const title = movement ? "Movement" : inspecting ? "Status" : physical ? "Physical attacks" : active.vehicleFire ? "Vehicle weapons" : "Weapons";
  weaponsTitle.textContent = title + " · " + unitName(active) + " at " + label(active.x, active.y);
  if (movement) {
    renderMovement(active);
    return;
  }
  if (inspecting) {
    const allegiance = document.createElement("span");
    allegiance.className = "status-allegiance " + (active.friendly ? "friendly" : "enemy");
    allegiance.textContent = active.friendly ? "Friendly" : "Enemy";
    weaponsTitle.prepend(allegiance, " ");
    renderStatus(active);
    return;
  }
  const detail = document.createElement("p");
  detail.textContent = shotPending ? "Waiting for MegaMek…" : previewError ||
    (defender ? unitName(defender) + " at " + label(defender.x, defender.y) :
      physical ? "Choose an opposing unit on the map or in the unit list." : "Tap the opposing unit.");
  if (physical) {
    weaponsContent.replaceChildren(detail);
    renderPhysicalOptions(active, defender);
    return;
  }
  const legend = document.createElement("p");
  legend.className = "arc-key";
  legend.textContent = active.vehicleFire
    ? "Filled hexes show the main firing arc. Outlined hexes show other weapon arcs."
    : "Filled hexes: front arc | Outlined hexes: extended arc";
  if (mekFireDraft?.facing != null) detail.append(" | Torso " + facings[mekFireDraft.facing] + " (Advanced)");
  if (shotSight) detail.append(" | " + shotSight);
  weaponsContent.replaceChildren(detail, legend);
  if (active.mekFire?.mounts?.length || active.mekFire?.canFlip || active.mekFire?.facings.some(facing => facing !== active.mekFire.facing)
      || active.vehicleFire?.main || active.vehicleFire?.front || active.gunnery?.length || options.some(weapon => weapon.ammoChoices?.length || weapon.modes?.choices.length)) {
    const advanced = document.createElement("button");
    advanced.type = "button";
    advanced.textContent = "Advanced options";
    advanced.setAttribute("aria-haspopup", "dialog");
    advanced.setAttribute("aria-controls", "gunnery-options");
    advanced.disabled = Boolean(shotPending || updatingTurret);
    advanced.addEventListener("click", () => openGunneryOptions(active));
    weaponsContent.append(advanced);
  }
  if (!active.support && defender && options.length) {
    const plan = document.createElement("button");
    plan.type = "button";
    plan.textContent = "Fire plan / split fire";
    plan.disabled = Boolean(shotPending || updatingTurret);
    plan.setAttribute("aria-haspopup", "dialog");
    plan.addEventListener("click", () => editFirePlan(active));
    weaponsContent.append(plan);
  }
  const chosen = options.filter(weapon => armed.has(weapon.id));
  if (active.heat && !active.vehicleFire && !active.support) {
    const { current, buildup, dissipation } = active.heat;
    const weaponHeat = chosen.reduce((total, weapon) => total + weapon.heat, 0);
    const estimate = Math.max(0, current + buildup + weaponHeat - dissipation);
    const heat = document.createElement("dl");
    heat.className = "heat-preview";
    for (const [caption, value] of [
      ["Current heat", current],
      ["Heat accrued", buildup],
      ["Selected weapons", "+" + weaponHeat],
      ["Available dissipation", dissipation],
      ["Estimated end heat", estimate]
    ]) {
      const term = document.createElement("dt");
      term.textContent = caption;
      const number = document.createElement("dd");
      number.textContent = value;
      heat.append(term, number);
    }
    weaponsContent.append(heat);
  }
  if (active.firingLevels?.length > 1) {
    const field = document.createElement("label");
    const levels = document.createElement("select");
    field.textContent = "Interior firing level ";
    levels.add(new Option("Current level", ""));
    for (const level of active.firingLevels) levels.add(new Option(level === 0 ? "Ground" : "Level " + level, level));
    levels.value = firingLevelDraft ?? "";
    levels.disabled = Boolean(shotPending || updatingTurret);
    levels.addEventListener("change", () => {
      firingLevelDraft = levels.value === "" ? undefined : Number(levels.value);
      if (target != null) chooseTarget(target, new Set(armed));
      else render();
    });
    field.append(levels);
    weaponsContent.append(field);
  }
  for (const weapon of options) {
    const button = document.createElement("button");
    button.type = "button";
    const toHit = /^\d+$/.test(weapon.toHit) ? "Needs " + weapon.toHit + "+" : weapon.toHit;
    const setting = active.gunnery?.find(item => item.id === weapon.id);
    const location = weapon.mount || setting?.location;
    button.textContent = weapon.name + (location ? " (" + location + ")" : "") +
      " | " + toHit + (active.vehicleFire || active.support ? "" : " | +" + weapon.heat + " heat");
    const mode = weapon.modes?.choices.find(choice => choice.id === weapon.modes.current);
    if (mode) button.textContent += " | " + mode.name;
    if (setting?.capacitor) button.textContent += " | Capacitor " + setting.capacitor.current;
    if (weapon.ammoRemaining != null) {
      const bin = weapon.ammoChoices?.find(item => item.id === (ammoDraft?.[weapon.id] ?? setting?.linked));
      button.textContent += " | " + (bin ? bin.name + " / " : "") + weapon.ammoRemaining + " left";
    }
    const pick = firePlan?.find(item => item.weapon === weapon.id);
    if (pick) {
      const enemy = state.snapshot.units.find(item => item.id === pick.target);
      const precision = weapon.precision?.find(p => p.aim === pick.aim && p.call === pick.call);
      button.textContent += " | " + (enemy ? unitName(enemy) + " #" + enemy.id : "Target unavailable");
      if (precision) button.textContent += " | " + precision.label;
    }
    button.disabled = (!weapon.available && !pick) || Boolean(shotPending);
    button.dataset.weapon = weapon.id;
    button.setAttribute("aria-pressed", String(armed.has(weapon.id)));
    button.addEventListener("click", () => {
      if (active.support) {
        const hadWeapon = armed.has(weapon.id);
        if (weapon.id === -2) {
          armed.clear();
          armed.add(-1);
          if (!hadWeapon) armed.add(-2);
        } else {
          armed.clear();
          if (!hadWeapon) armed.add(weapon.id);
        }
      } else if (firePlan) {
        const picks = pick ? firePlan.filter(item => item.weapon !== weapon.id)
          : [...firePlan, { weapon: weapon.id, target }];
        firePlan = picks.length ? picks : undefined;
        chooseTarget(target, new Set(picks.map(item => item.weapon)));
        return;
      } else if (!armed.delete(weapon.id)) armed.add(weapon.id);
      render();
      weaponsContent.querySelector(`[data-weapon="${weapon.id}"]`)?.focus({ preventScroll: true });
    });
    weaponsContent.append(button);
  }
  if (chosen.length) {
    const modifiers = document.createElement("ul");
    modifiers.className = "shot-modifiers";
    for (const weapon of chosen) {
      const detail = document.createElement("li");
      detail.textContent = weapon.name + " · " + weapon.modifiers;
      modifiers.append(detail);
    }
    weaponsContent.append(modifiers);
  }
  const fire = document.createElement("button");
  fire.type = "button";
  fire.textContent = chosen.length ? "Fire " + chosen.length + (chosen.length === 1 ? " weapon" : " weapons") : "Fire selected weapons";
  const aerospaceBlocking = state.hostedAerospace?.blocksFire || state.assetTagPending;
  fire.disabled = !chosen.length || chosen.some(weapon => !weapon.available) || Boolean(shotPending || updatingTurret || aerospaceBlocking);
  if (chosen.length && defender) {
    const ammo = Object.fromEntries(chosen.filter(weapon => ammoDraft?.[weapon.id] != null)
      .map(weapon => [weapon.id, ammoDraft[weapon.id]]));
    const order = { target: defender.id, illuminate, plan: firePlan, weapons: chosen.map(weapon => weapon.id), turrets: turretDraft,
      mek: mekFireDraft, ammo: Object.keys(ammo).length ? ammo : undefined, firingLevel: firingLevelDraft };
    fire.addEventListener("click", () => declareShot(active.id, order));
  }
  const hold = document.createElement("button");
  hold.type = "button";
  hold.textContent = "Hold fire";
  hold.disabled = Boolean(shotPending || updatingTurret || aerospaceBlocking);
  hold.addEventListener("click", () => declareShot(active.id, { turrets: turretDraft, mek: mekFireDraft,
    ...(illuminate && canIlluminate && defender ? { target: defender.id, illuminate: true } : {}) }));
  weaponsContent.append(fire, hold);
  if (defender && (canIlluminate || illuminate)) {
    const light = document.createElement("button");
    light.type = "button";
    light.textContent = illuminate ? "Illumination on" : "Illuminate target";
    light.setAttribute("aria-pressed", String(illuminate));
    light.disabled = Boolean(shotPending || updatingTurret || aerospaceBlocking);
    light.onclick = () => { illuminate = !illuminate; chooseTarget(defender.id, new Set(armed)); };
    weaponsContent.append(light);
    if (illuminate && canIlluminate) {
      hold.textContent = "Illuminate only";
    }
  }
  if (active.findClub) {
    const find = document.createElement("button");
    find.type = "button";
    find.textContent = "Find club";
    find.disabled = hold.disabled;
    find.addEventListener("click", () => {
      if (window.confirm("Find a club instead of firing this turn?")) declareShot(active.id, { findClub: true });
    });
    weaponsContent.append(find);
  }
  for (const recovery of active.recovery ?? []) {
    const clear = document.createElement("button");
    clear.type = "button";
    clear.textContent = recovery.label;
    clear.disabled = hold.disabled;
    clear.addEventListener("click", () => {
      if (window.confirm(recovery.label + " instead of firing this turn?")) declareShot(active.id, { recovery: recovery.id });
    });
    weaponsContent.append(clear);
  }
  if (defender && state.indirectSpotting) {
    const spot = document.createElement("button");
    spot.type = "button";
    spot.textContent = "Spot instead of firing";
    spot.disabled = Boolean(shotPending || aerospaceBlocking);
    spot.addEventListener("click", () => declareShot(active.id, { target: defender.id, spot: true }));
    weaponsContent.append(spot);
  }
  if (aerospaceBlocking) {
    const support = document.createElement("button");
    support.type = "button";
    support.textContent = "Review support declarations";
    support.addEventListener("click", () => strikeHud.click());
    weaponsContent.append(support);
  }
}

function damageBand({ current, original }) {
  if (current === 0) return "depleted";
  return current * 2 < original ? "critical" : "damaged";
}

const statusAdvanced = document.querySelector("#status-advanced");
let equipmentView;
let equipmentSending = false;

statusAdvanced.addEventListener("close", () => {
  document.querySelector("#status-advanced-trigger")?.focus({ preventScroll: true });
});

function openStatusAdvanced(unit) {
  equipmentView = { gameId: state.gameId, unit: unit.id };
  updateStatusAdvanced(unit.advancedStatus);
  statusAdvanced.showModal();
}

async function configureEquipment(order) {
  const view = equipmentView;
  const content = statusAdvanced.querySelector(".status-equipment");
  equipmentSending = true;
  for (const control of content.querySelectorAll("button, select")) control.disabled = true;
  try {
    const response = await fetch("/api/equipment", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId: view.gameId, unit: view.unit, ...order })
    });
    const advanced = await response.json();
    if (!response.ok) throw new Error(advanced.error);
    if (equipmentView === view) {
      view.accepted = advanced;
      view.error = "";
    }
  } catch (error) {
    if (equipmentView === view) view.error = error.message;
  } finally {
    equipmentSending = false;
    if (statusAdvanced.open && equipmentView === view) {
      view.rendered = undefined;
      updateStatusAdvanced();
    }
  }
}

function updateStatusAdvanced(accepted) {
  const unit = state.gameId === equipmentView?.gameId
    && state.snapshot.units.find(candidate => candidate.id === equipmentView.unit);
  const pending = equipmentView?.accepted;
  const data = accepted ?? (pending && state.revision < pending.revision ? pending.status : unit?.advancedStatus);
  if (!unit || !data) {
    if (statusAdvanced.open) statusAdvanced.close();
    return;
  }
  if (equipmentSending) return;
  const signature = JSON.stringify([data, equipmentView.error, state.snapshot.round, state.snapshot.phase]);
  if (equipmentView.rendered === signature) return;
  equipmentView.rendered = signature;
  statusAdvanced.querySelector("h2").textContent = unit.name + " advanced status";
  const content = statusAdvanced.querySelector(".status-equipment");
  content.replaceChildren();
  if (equipmentView.error) {
    const error = document.createElement("p");
    error.setAttribute("role", "alert");
    error.textContent = equipmentView.error;
    content.append(error);
  }
  if (data.network) {
    const net = data.network;
    const group = document.createElement("div");
    const label = document.createElement("label");
    label.textContent = net.name + (net.number < 0 ? "" : net.number ? " | Network " + net.number : " | Unlinked");
    group.append(label);
    if (net.editable) {
      const select = document.createElement("select");
      select.id = "status-network";
      label.htmlFor = select.id;
      select.add(new Option("Unlinked", 0));
      for (let n = 1; n <= 12; n++) select.add(new Option("Network " + n, n));
      select.value = net.number;
      const { round, phase } = state.snapshot;
      select.onchange = () => configureEquipment({ network: Number(select.value), round, phase });
      group.append(select);
    }
    const members = document.createElement("p");
    members.textContent = net.members.length + "/" + net.capacity + " | " + net.members.join(", ");
    content.append(group, members);
  }
  if (data.sensors) {
    const row = document.createElement("div");
    const label = document.createElement("label");
    label.textContent = "Sensors | " + data.sensors.current + " | Switch at end of turn";
    const selector = document.createElement("select");
    selector.id = "next-sensor";
    label.htmlFor = selector.id;
    for (const choice of data.sensors.choices) {
      const option = new Option(choice.name + (choice.available ? "" : " (disabled)"), choice.id);
      option.disabled = !choice.available;
      selector.add(option);
    }
    selector.value = data.sensors.next;
    selector.disabled = !data.sensors.enabled || equipmentSending;
    selector.onchange = () => configureEquipment({ sensor: Number(selector.value) });
    row.append(label, selector);
    content.append(row);
  }
  if (data.ammo.length && !data.ammoDumping) {
    const rules = document.createElement("p");
    rules.textContent = "Ammo dumping requires Total Warfare rules.";
    content.append(rules);
  }
  for (const bin of data.ammo) {
    const row = document.createElement("div");
    const label = document.createElement("span");
    label.textContent = bin.name + " (" + bin.location + ") | " + bin.remaining + " rounds"
      + (bin.dumping ? " | Dumping" : bin.pending ? " | Dump queued" : "");
    const button = document.createElement("button");
    button.type = "button";
    button.disabled = !bin.enabled;
    button.textContent = bin.pending ? "Cancel dump" : "Dump ammo";
    button.addEventListener("click", () => {
      const dump = !bin.pending;
      if (window.confirm(dump ? "Dump the remaining " + bin.remaining + " rounds of " + bin.name + "?"
        : "Cancel the queued dump for " + bin.name + "?")) configureEquipment({ equipment: bin.id, dump });
    });
    row.append(label, button);
    content.append(row);
  }
  for (const item of data.equipment) {
    const row = document.createElement("div");
    const label = document.createElement("label");
    label.textContent = item.name + " (" + item.location + ") | " + item.current;
    const selector = document.createElement("select");
    selector.add(new Option("Choose mode", ""));
    for (const mode of item.choices) {
      const timing = mode.id === item.pending ? " (queued)" : mode.immediate ? "" : " (next round)";
      selector.add(new Option(mode.name + timing, mode.id));
    }
    selector.value = item.pending ?? "";
    selector.disabled = !item.enabled;
    const apply = document.createElement("button");
    apply.type = "button";
    apply.textContent = "Apply";
    apply.disabled = true;
    selector.addEventListener("change", () => { apply.disabled = selector.value === ""; });
    apply.addEventListener("click", () => configureEquipment({ equipment: item.id, mode: Number(selector.value) }));
    label.append(selector);
    row.append(label, apply);
    content.append(row);
  }
}

const criticalChart = document.querySelector("#critical-chart");
let criticalChartGame;
let criticalChartUnit;
let criticalChartContent;

criticalChart.addEventListener("close", () => {
  document.querySelector("#critical-chart-trigger")?.focus({ preventScroll: true });
});

const criticalChartColumns = [
  ["LA", "FLL", "LT", "LL", "RLL"],
  ["HD", "CT", "CL"],
  ["RA", "FRL", "RT", "RL", "RRL"]
];

function updateCriticalChart() {
  const unit = state.gameId === criticalChartGame && state.snapshot.units.find(item => item.id === criticalChartUnit);
  if (!unit?.locations?.some(location => location.criticals?.length)) {
    criticalChart.close();
    return;
  }
  const content = JSON.stringify(unit.locations);
  if (criticalChartContent === content) return;
  criticalChartContent = content;
  criticalChart.querySelector("h2").textContent = unit.name + " critical hit chart";
  const locations = criticalChart.querySelector(".critical-locations");
  const sections = new Map();
  for (const location of unit.locations) {
    if (!location.criticals?.length) continue;
    const section = document.createElement("section");
    const heading = document.createElement("h3");
    const damaged = location.destroyed || location.criticals.some(slot => slot.damage.length)
      || [location.front, location.rear, location.structure].some(value => value && value.current < value.original);
    heading.textContent = location.name + (location.destroyed ? " (Destroyed)" : damaged ? " (Damaged)" : "");
    heading.classList.toggle("critical-damage", damaged && !location.destroyed);
    section.classList.toggle("critical-destroyed", location.destroyed);
    section.append(heading);
    let slots;
    let group;
    for (const slot of location.criticals) {
      const slotGroup = Math.floor((slot.slot - 1) / 6);
      if (slotGroup !== group) {
        group = slotGroup;
        const block = document.createElement("div");
        block.className = "critical-slot-group";
        slots = document.createElement("ol");
        slots.className = "critical-slots";
        block.append(slots);
        section.append(block);
      }
      const item = document.createElement("li");
      item.value = slot.slot;
      item.textContent = slot.name ?? "Empty";
      if (slot.damage.length) {
        const destroyed = slot.damage.some(status => status === "Destroyed" || status === "Missing");
        item.classList.add(destroyed ? "critical-destroyed" : "critical-damage");
        item.append(" | " + slot.damage.join(", "));
      }
      for (const bin of slot.ammo ?? []) {
        const count = document.createElement("span");
        const name = slot.ammo.length > 1 ? bin.name + " " : "";
        count.textContent = name + bin.remaining + " / " + bin.capacity + " rounds"
          + (bin.usable < bin.remaining ? " (" + bin.usable + " usable)" : "");
        item.append(" | ", count);
      }
      slots.append(item);
    }
    sections.set(location.code, section);
  }
  const columns = criticalChartColumns.map(codes => {
    const column = document.createElement("div");
    column.className = "critical-column";
    for (const code of codes) {
      if (!sections.has(code)) continue;
      column.append(sections.get(code));
      sections.delete(code);
    }
    return column;
  });
  columns[1].append(...sections.values());
  locations.replaceChildren(...columns.filter(column => column.childElementCount));
}

// Each entry gives the native location code, polygon, and label center.
const bipedIntegrity = [
  ["HD", "102,8 138,8 151,32 143,50 97,50 89,32", 120, 26],
  ["RT", "63,45 89,38 97,50 103,100 92,116 66,109 51,67", 77, 71],
  ["CT", "97,50 143,50 137,100 131,113 109,113 103,100", 120, 74],
  ["LT", "151,38 177,45 189,67 174,109 148,116 137,100 143,50", 163, 71],
  ["RA", "51,61 42,68 34,88 41,96 34,119 25,129 20,153 28,164 28,172 46,172 50,164 61,154 67,128 60,117 65,102", 43, 131],
  ["LA", "189,61 198,68 206,88 199,96 206,119 215,129 220,153 212,164 212,172 194,172 190,164 179,154 173,128 180,117 175,102", 197, 131],
  ["RL", "72,117 96,117 107,141 92,171 82,188 78,198 90,202 98,215 47,215 55,203 66,198 71,181 63,166 62,144", 83, 149],
  ["LL", "168,117 144,117 133,141 148,171 158,188 162,198 150,202 142,215 193,215 185,203 174,198 169,181 177,166 178,144", 157, 149]
];

const quadIntegrity = [
  ["HD", "107,58 133,58 145,81 138,94 102,94 95,81", 120, 74],
  ["LT", "66,94 102,94 102,149 69,149 56,136 56,109", 80, 117],
  ["CT", "102,94 138,94 145,105 145,138 138,153 102,153 95,138 95,105", 120, 117],
  ["RT", "138,94 174,94 184,109 184,136 171,149 138,149", 160, 117],
  ["FLL", "25,18 47,18 55,28 52,36 66,54 70,74 81,94 66,94 60,104 50,88 40,100 32,119 16,119 22,108 30,87 22,77 18,58 26,36 18,30", 43, 58],
  ["FRL", "215,18 193,18 185,28 188,36 174,54 170,74 159,94 174,94 180,104 190,88 200,100 208,119 224,119 218,108 210,87 218,77 222,58 214,36 222,30", 197, 58],
  ["RLL", "64,144 80,149 86,160 69,174 65,188 51,203 50,209 58,214 20,214 25,204 34,199 37,185 30,174 37,158 51,146", 55, 168],
  ["RRL", "176,144 160,149 154,160 171,174 175,188 189,203 190,209 182,214 220,214 215,204 206,199 203,185 210,174 203,158 189,146", 185, 168]
];

function integrityBand(armor, structure, destroyed) {
  if (destroyed) return "destroyed";
  if ((structure && structure.current < structure.original)
      || (armor?.original > 0 && armor.current * 2 <= armor.original)) return "severe";
  return armor && armor.current < armor.original ? "moderate" : "intact";
}

function integrityChart(unit) {
  const locations = new Map(unit.locations.map(location => [location.code, location]));
  const layout = [bipedIntegrity, quadIntegrity].find(variant =>
    variant.length === locations.size && variant.every(([code]) => locations.has(code)));
  if (!layout) return null;
  const panel = document.createElement("section");
  panel.className = "unit-integrity";
  panel.setAttribute("aria-label", unit.name + " unit integrity");
  const key = document.createElement("p");
  key.className = "integrity-key";
  key.textContent = "Armor / Structure";
  for (const band of ["intact", "moderate", "severe", "destroyed"]) {
    const label = document.createElement("span");
    label.className = "integrity-" + band;
    label.textContent = band;
    key.append(label);
  }
  const svg = document.createElementNS(svgNamespace, "svg");
  svg.setAttribute("viewBox", "0 0 240 222");
  svg.setAttribute("role", "img");
  svg.setAttribute("aria-labelledby", "integrity-title integrity-description");
  const title = document.createElementNS(svgNamespace, "title");
  title.id = "integrity-title";
  title.textContent = unit.name + " front armor and structure";
  const description = document.createElementNS(svgNamespace, "desc");
  description.id = "integrity-description";
  const defs = document.createElementNS(svgNamespace, "defs");
  const pattern = document.createElementNS(svgNamespace, "pattern");
  pattern.id = "integrity-hatching";
  pattern.setAttribute("patternUnits", "userSpaceOnUse");
  pattern.setAttribute("width", "6");
  pattern.setAttribute("height", "6");
  pattern.setAttribute("patternTransform", "rotate(45)");
  const hatch = document.createElementNS(svgNamespace, "path");
  hatch.setAttribute("d", "M0 0V6");
  pattern.append(hatch);
  defs.append(pattern);
  svg.append(title, description, defs);
  const summaries = [];
  for (const [code, points, x, y] of layout) {
    const location = locations.get(code);
    const { front, structure, destroyed } = location;
    const band = integrityBand(front, structure, destroyed);
    const summary = location.name + ", " + (destroyed ? "destroyed" : band)
      + ", armor " + (front ? front.current + " of " + front.original : "unavailable")
      + ", structure " + (structure ? structure.current + " of " + structure.original : "unavailable");
    summaries.push(summary);
    const part = document.createElementNS(svgNamespace, "g");
    part.classList.add("integrity-" + band);
    part.dataset.location = code;
    const tooltip = document.createElementNS(svgNamespace, "title");
    tooltip.textContent = summary;
    const shape = document.createElementNS(svgNamespace, "polygon");
    shape.setAttribute("points", points);
    const label = document.createElementNS(svgNamespace, "text");
    label.setAttribute("x", x);
    label.setAttribute("y", y);
    label.textContent = ({ HD: "H", FLL: "FL", FRL: "FR", RLL: "RL", RRL: "RR" })[code] ?? code;
    const values = document.createElementNS(svgNamespace, "text");
    values.setAttribute("x", x);
    values.setAttribute("y", y + 12);
    values.textContent = (front?.current ?? "?") + "/" + (structure?.current ?? "?");
    part.append(tooltip, shape, label, values);
    svg.append(part);
  }
  description.textContent = summaries.join(". ");
  panel.append(key, svg);
  const rear = document.createElement("div");
  rear.className = "integrity-rear";
  rear.textContent = "Rear armor";
  const order = layout === quadIntegrity ? ["LT", "CT", "RT"] : ["RT", "CT", "LT"];
  for (const code of order) {
    const location = locations.get(code);
    if (!location.rear) continue;
    const value = document.createElement("span");
    value.className = "integrity-" + integrityBand(location.rear, null, location.destroyed);
    value.textContent = code.charAt(0) + " " + location.rear.current;
    value.title = location.name + " rear armor, " + location.rear.current + " of " + location.rear.original;
    value.setAttribute("aria-label", value.title);
    rear.append(value);
  }
  if (rear.childElementCount) panel.append(rear);
  return panel;
}

function renderTransport(unit) {
  const transport = unit.transport;
  const panel = document.createElement("section");
  const heading = document.createElement("h3");
  heading.textContent = "Infantry transport";
  const cargo = document.createElement("p");
  cargo.textContent = transport.aboard.length
    ? "Aboard ? " + transport.aboard.map(passenger => passenger.name + " (#" + passenger.id + ")").join(", ")
    : "No infantry aboard";
  panel.append(heading, cargo);
  for (const [action, passengers] of [["LOAD", transport.load], ["UNLOAD", transport.unload]]) {
    for (const passenger of passengers) {
      const button = document.createElement("button");
      button.type = "button";
      button.textContent = (action === "LOAD" ? "Load " : "Unload ") + passenger.name + " (#" + passenger.id + ")"
        + (action === "LOAD" && passenger.hex ? " at " + label(passenger.hex.x, passenger.hex.y) : "");
      button.disabled = Boolean(sending || pending);
      button.addEventListener("click", () => toggleDrawer("movement", { action, passenger: passenger.id }));
      panel.append(button);
    }
  }
  return panel;
}

function renderAssetTransport(unit) {
  const transport = unit.assetTransport;
  const panel = document.createElement("section");
  const heading = document.createElement("h3");
  heading.textContent = "Asset transport";
  const cargo = document.createElement("p");
  cargo.textContent = transport.used + "/" + transport.capacity + " capacity used"
    + (transport.aboard.length ? " ? " + transport.aboard.map(passenger => passenger.name).join(", ") : "");
  const status = document.createElement("p");
  status.setAttribute("role", "status");
  panel.append(heading, cargo);
  for (const [action, passengers] of [["LOAD", transport.load], ["UNLOAD", transport.unload]]) {
    for (const passenger of passengers) {
      const button = document.createElement("button");
      button.type = "button";
      const queued = transport.pending.includes(passenger.id);
      button.disabled = queued;
      button.textContent = (queued ? "Queued: " : action === "LOAD" ? "Board: " : "Dismount: ") + passenger.name;
      button.addEventListener("click", async () => {
        button.disabled = true;
        status.textContent = "";
        try {
          const response = await fetch("/api/asset-transport", {
            method: "POST", headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ gameId: state.gameId, round: state.snapshot.round, unit: unit.id, passenger: passenger.id, action })
          });
          const reply = await response.json();
          if (!response.ok) throw new Error(reply.error);
          button.textContent = "Queued: " + passenger.name;
          status.textContent = "Resolves at the end of movement.";
          await poll();
        } catch (error) {
          status.textContent = error.message;
          button.disabled = false;
        }
      });
      panel.append(button);
    }
  }
  panel.append(status);
  return panel;
}

function renderStatus(unit) {
  if (unit.support) {
    const asset = unit.support;
    const stats = document.createElement("dl");
    stats.className = "support-stats";
    for (const [label, value] of [
      ["Movement", asset.movement], ["TMM", asset.tmm], ["Range", asset.range],
      ["Skill", asset.skill + " (" + asset.grade + ")"], ["Damage", asset.damage],
      ["Threshold", asset.threshold], ["Destroy Check", asset.check + " / " + asset.originalCheck],
      ["Cost", asset.bsp + " BSP | " + asset.bv + " BV"], ["Specials", asset.specials || "None"]
    ]) {
      const term = document.createElement("dt");
      const detail = document.createElement("dd");
      term.textContent = label;
      detail.textContent = value;
      stats.append(term, detail);
    }
    weaponsContent.replaceChildren(...(unit.assetTransport ? [stats, renderAssetTransport(unit)] : [stats]));
    return;
  }
  const hasCriticals = unit.locations.some(location => location.criticals?.length);
  const button = document.createElement("button");
  if (hasCriticals) {
    button.id = "critical-chart-trigger";
    button.type = "button";
    button.textContent = "CRTL";
    button.setAttribute("aria-label", "Critical hit chart");
    button.setAttribute("aria-haspopup", "dialog");
    button.setAttribute("aria-controls", criticalChart.id);
    button.addEventListener("click", () => {
      criticalChartGame = state.gameId;
      criticalChartUnit = unit.id;
      criticalChartContent = undefined;
      updateCriticalChart();
      criticalChart.querySelector(".critical-locations").scrollTop = 0;
      criticalChart.showModal();
    });
  }

  const actions = document.createElement("div");
  actions.className = "status-actions";
  if (unit.conversion) {
    const form = document.createElement("strong");
    form.textContent = unit.conversion.current;
    actions.append(form);
  }
  for (const member of unit.crew ?? []) {
    const line = document.createElement("small");
    line.textContent = (member.name || "Crew") + " | P/G " + member.piloting + "/" + member.gunnery
      + " | " + member.hits + (member.hits === 1 ? " hit" : " hits") + " | " + member.condition
      + (member.ejection ? " | Auto-eject " + (member.ejection.automatic ? "on" : "off") : "");
    actions.append(line);
    if (member.traits?.length) {
      const traits = document.createElement("details");
      const title = document.createElement("summary");
      title.textContent = "Pilot options and quirks (" + member.traits.length + ")";
      traits.append(title);
      for (const name of member.traits) {
        const item = document.createElement("div");
        item.textContent = name;
        traits.append(item);
      }
      actions.append(traits);
    }
  }
  if (hasCriticals) actions.append(button);
  if (unit.advancedStatus) {
    const advanced = document.createElement("button");
    advanced.id = "status-advanced-trigger";
    advanced.type = "button";
    advanced.textContent = "Advanced";
    advanced.setAttribute("aria-haspopup", "dialog");
    advanced.setAttribute("aria-controls", statusAdvanced.id);
    advanced.addEventListener("click", () => openStatusAdvanced(unit));
    actions.append(advanced);
  }
  if (unit.transport) actions.append(renderTransport(unit));
  if (unit.assetTransport) actions.append(renderAssetTransport(unit));
  const chart = integrityChart(unit);
  if (chart) {
    const layout = document.createElement("div");
    layout.className = "status-integrity-layout";
    layout.append(chart);
    if (actions.childElementCount) layout.append(actions);
    weaponsContent.replaceChildren(layout);
    return;
  }

  const table = document.createElement("table");
  table.className = "location-status";
  const caption = table.createCaption();
  caption.textContent = "Current / original points";
  const header = table.createTHead().insertRow();
  for (const text of ["Location", "Armor", "Rear", unit.conventionalInfantry ? "Troopers" : "Internal"]) {
    const cell = document.createElement("th");
    cell.scope = "col";
    cell.textContent = text;
    header.append(cell);
  }
  const body = table.createTBody();
  for (const location of unit.locations) {
    const row = body.insertRow();
    row.dataset.location = location.code;
    const label = document.createElement("th");
    label.scope = "row";
    label.textContent = location.name + " (" + location.code + ")";
    if (location.destroyed) label.textContent += " · Destroyed";
    row.append(label);
    for (const value of [location.front, location.rear, location.structure]) {
      const cell = row.insertCell();
      cell.textContent = value ? value.current + " / " + value.original : "—";
      if (value && value.current < value.original) {
        cell.classList.add(damageBand(value));
      }
    }
  }
  weaponsContent.replaceChildren(...(actions.childElementCount ? [actions, table] : [table]));
}

function renderPhysicalOptions(active, defender) {
  const controls = active.physicalControls;
  if (controls?.facings.length > 1) {
    const facing = document.createElement("select");
    facing.setAttribute("aria-label", "Physical torso twist");
    facing.add(new Option("Current facing / " + facings[controls.current], ""));
    for (const side of controls.facings) {
      if (side !== controls.current) facing.add(new Option("Twist " + facings[side], side));
    }
    facing.value = physicalFacing ?? "";
    facing.disabled = Boolean(shotPending);
    facing.addEventListener("change", () => {
      physicalFacing = facing.value === "" ? undefined : Number(facing.value);
      if (target != null) chooseTarget(target);
      else render();
    });
    weaponsContent.append(facing);
  }
  function special(caption, order) {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = caption;
    button.disabled = Boolean(shotPending);
    button.addEventListener("click", () => {
      if (window.confirm(caption + " instead of another physical action?")) submitDeclaration("physical", active.id, order);
    });
    weaponsContent.append(button);
  }
  if (controls?.demolition) special(controls.demolition, { attack: "DEMOLITION" });
  if (controls?.dodge) special("Dodge", { attack: "DODGE", facing: physicalFacing });
  if (physicalFacing == null) for (const hex of controls?.woods ?? []) special("Clear woods " + label(hex.x, hex.y), { woods: hex });
  for (const attack of options) {
    const button = document.createElement("button");
    button.type = "button";
    button.dataset.attack = attack.id;
    const repeated = controls?.meleeMaster && /PUNCH|KICK|^CLUB-/.test(attack.id) && !attack.id.includes("ZWEI");
    button.textContent = attack.name + (repeated ? " (Melee Master x2)" : "") + " · " +
      (/^\d+$/.test(attack.toHit) ? "Needs " + attack.toHit + "+" : attack.toHit);
    button.disabled = !attack.available || Boolean(shotPending);
    button.title = attack.modifiers;
    button.setAttribute("aria-pressed", String(physicalAttack === attack.id));
    button.addEventListener("click", () => {
      physicalAttack = attack.id;
      render();
      weaponsContent.querySelector(`[data-attack="${attack.id}"]`)?.focus({ preventScroll: true });
    });
    weaponsContent.append(button);
  }
  const chosen = options.find(attack => attack.id === physicalAttack);
  const commit = document.createElement("button");
  commit.type = "button";
  commit.textContent = "Commit attack";
  commit.disabled = !chosen?.available || Boolean(shotPending);
  const withLight = chosen && chosen.id !== "LIGHT" && options.some(a => a.id === "LIGHT");
  if (withLight) {
    const row = document.createElement("label");
    const box = document.createElement("input");
    box.type = "checkbox";
    box.checked = illuminate;
    box.onchange = () => { illuminate = box.checked; };
    row.append(box, " Illuminate target");
    weaponsContent.append(row);
  }
  if (chosen && defender) {
    const modifiers = document.createElement("p");
    modifiers.textContent = chosen.modifiers;
    weaponsContent.append(modifiers);
    commit.addEventListener("click", () => declarePhysical(active.id, { attack: chosen.id, target: defender.id, illuminate: Boolean(withLight && illuminate) }));
  }
  const pass = document.createElement("button");
  pass.type = "button";
  pass.textContent = physicalFacing == null ? "Pass" : "Commit twist only";
  pass.disabled = Boolean(shotPending);
  pass.addEventListener("click", () => declarePhysical(active.id, {}));
  weaponsContent.append(commit, pass);
}

function declarePhysical(unit, order) {
  if (order.attack && (order.attack !== physicalAttack || order.target !== target)) return;
  submitDeclaration("physical", unit, { ...order, facing: physicalFacing });
}

function declareShot(unit, order) {
  if (order.weapons && (order.target !== target || order.weapons.length !== armed.size ||
        !order.weapons.every(weapon => armed.has(weapon)))) return;
  submitDeclaration("weapons", unit, order);
}

async function submitDeclaration(mode, unit, order) {
  if (shotPending || drawer !== mode || selected !== unit ||
      !state.snapshot.units.some(candidate => candidate.id === unit &&
        (mode === "physical" ? candidate.physical : candidate.fireable))) return;
  shotPending = { unit, mode };
  previewError = "";
  const gameId = state.gameId;
  render();
  try {
    const response = await fetch(mode === "physical" ? "/api/physical" : "/api/fire", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId, id: crypto.randomUUID(), unit, ...order })
    });
    const payload = await response.json();
    if (!response.ok) throw new Error(payload.error);
  } catch (error) {
    if (state.gameId === gameId) {
      shotPending = undefined;
      previewError = error.message;
      render();
    }
  }
}

function phaseName(id) {
  const names = { PREMOVEMENT: "Pre-movement", PREFIRING: "Pre-firing", PRE_FIRING: "Pre-firing",
    PREEND_DECLARATIONS: "End-of-round declarations" };
  return names[id] ?? id.toLowerCase().replaceAll("_", " ").replace(/^./, first => first.toUpperCase());
}

function phaseReportForReview() {
  const phase = state.snapshot.phase;
  const combatReports = ["FIRING_REPORT", "PHYSICAL_REPORT"];
  if (state.phaseReports?.[phase] && !combatReports.includes(phase)) return phase;
  if (!state.asyncReports) return undefined;
  const reports = Object.values(state.phaseReports ?? {}).filter(entry => !combatReports.includes(entry.phase));
  return reports.reverse().sort((a, b) => b.round - a.round)[0]?.phase;
}

function reportFor(phase) {
  const entry = state.phaseReports?.[phase];
  if (entry) return entry;
  const text = phase === "FIRING_REPORT" ? state.firingReport :
    phase === "PHYSICAL_REPORT" ? state.physicalReport : "";
  return text ? { round: state.snapshot.round, phase, text } : undefined;
}

const reportHistory = document.querySelector("#report-history");
const reportPicker = reportHistory.querySelector("select");
let displayedReports = [];

function displayReport(entry) {
  currentReport = { gameId: state.gameId, ...entry };
  resultsTitle.textContent = entry.phase === "FIRING_REPORT" ? "Firing results" :
    entry.phase === "PHYSICAL_REPORT" ? "Physical results" : phaseName(entry.phase);
  combatReport.textContent = entry.text || "MegaMek has no details to report for this phase.";
  combatReport.scrollTop = 0;
}

function openResults(phase) {
  const entry = reportFor(phase);
  if (!entry) return;
  radar.close();
  const activeInitiative = phase === "INITIATIVE_REPORT" && phase === state.snapshot.phase;
  displayedReports = state.asyncReports && !activeInitiative ? [...(state.reportHistory ?? [])].reverse() : [];
  reportHistory.hidden = displayedReports.length < 2;
  if (!reportHistory.hidden) {
    reportPicker.replaceChildren(...displayedReports.map((report, index) =>
      new Option("Round " + report.round + " | " + phaseName(report.phase), index)));
    reportPicker.value = displayedReports.findIndex(report => report.phase === entry.phase && report.round === entry.round);
  }
  const networks = document.querySelector("#initiative-networks");
  networks.replaceChildren();
  if (activeInitiative) {
    for (const unit of state.snapshot.units.filter(unit => unit.advancedStatus?.network?.editable)) {
      const button = document.createElement("button");
      button.type = "button";
      button.textContent = unit.advancedStatus.network.name + " | " + unit.name + " #" + unit.id;
      button.onclick = () => {
        const current = state.snapshot.units.find(next => next.id === unit.id);
        if (current?.advancedStatus?.network?.editable) openStatusAdvanced(current);
      };
      networks.append(button);
    }
  }
  networks.hidden = !networks.childElementCount;
  displayReport(entry);
  if (!results.open) results.showModal();
}

reportPicker.addEventListener("change", () => {
  const report = displayedReports[Number(reportPicker.value)];
  if (report) displayReport(report);
});

function dismissDrawer() {
  const opener = drawer === "deployment" ? deployHud : drawer === "movement" ? mvnt : drawer === "status" ? statusHud : drawer === "physical" ? phys : wpns;
  if (drawer === "status" && previousDrawer) {
    drawer = previousDrawer;
    previousDrawer = undefined;
  } else resetDrawer();
  render();
  opener.focus({ preventScroll: true });
}

function toggleDrawer(mode, transport) {
  if (drawer === "status" && previousDrawer === mode && !transport) {
    dismissDrawer();
    if (mode === "movement" && movementControlsHidden) {
      movementControlsHidden = false;
      render();
    }
  } else if (mode === "status" && drawer && drawer !== "status") {
    previousDrawer = drawer;
    drawer = "status";
    render();
    closeWeapons.focus({ preventScroll: true });
  } else if (mode === "movement" && movementControlsHidden) {
    drawer = mode;
    previousDrawer = undefined;
    movementControlsHidden = false;
    render();
  } else if (drawer === mode) dismissDrawer();
  else {
    resetDrawer();
    drawer = mode;
    const planned = state.plannedTwists?.[selected];
    if (planned != null) {
      const actor = state.snapshot.units.find(unit => unit.id === selected);
      if (mode === "weapons" && actor?.mekFire?.facings.includes(planned)) mekFireDraft = { facing: planned, flipArms: false };
      if (mode === "physical" && actor?.physicalControls?.facings.includes(planned)) physicalFacing = planned;
    }
    weaponsContent.scrollTop = 0;
    if (mode === "movement") {
      const unit = state.snapshot.units.find(unit => unit.id === selected);
      destination = undefined;
      moveDraft = unit.movement.flight ? { flight: [], x: unit.x, y: unit.y, route: [] } :
        { mode: unit.support?.jump ? "JUMP" : state.autoMovement && !unit.support ? "AUTO" : "WALK",
        x: unit.x, y: unit.y, route: [], transport };
      plotMovement({});
    } else render();
  }
}

function groundSupport() {
  return [
    ...state.snapshot.units.filter(unit => unit.support && unit.friendly),
    ...state.snapshot.deployments.filter(unit => unit.supportAsset)
  ];
}

function openStrikeConfirmation(name, targetSummary, spotting = false) {
  strikeLevel.hidden = !strikeDraft?.canTargetRoof;
  strikeLevelChoice.value = "interior";
  strikeDraftIsSpot = spotting;
  strikeConfirm.textContent = spotting ? "Confirm spotting" : "Confirm";
  document.querySelector("#strike-title").textContent = "Declare " + name;
  document.querySelector("#strike-target").textContent = targetSummary;
  strikeError.textContent = "";
  strikeDialog.showModal();
  render();
}

function drawHostedAerospace() {
  const flow = state.hostedAerospace;
  aerospacePanel.hidden = !flow;
  if (!flow) {
    aerospaceViewKey = undefined;
    return;
  }
  const cardNames = {
    LIGHT_AIR_COVER: "Light Air Cover", HEAVY_AIR_COVER: "Heavy Air Cover"
  };
  const signature = JSON.stringify([state.gameId, flow, aerospacePending]);
  if (signature === aerospaceViewKey) return;
  aerospaceViewKey = signature;
  aerospacePanel.replaceChildren();
  function action(label, run, disabled = false) {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = label;
    button.disabled = aerospacePending || disabled;
    button.addEventListener("click", run);
    return button;
  }
  for (const option of flow.offense) {
    const text = option.inventory.name + " | " + option.remaining + " available";
    aerospacePanel.append(action(text, () => {
      hostedAirCard = option.card;
      airTargeting = true;
      strikeTargeting = strafeTargeting = mineTargeting = false;
      supportDialog.close();
      message = "Choose a highlighted target for " + option.inventory.name + ".";
      render();
    }, !option.inventory.canDeclare || !option.inventory.targets.length && !option.inventory.structures.length));
  }
  if (flow.lockRequired) aerospacePanel.append(action("Finish attack declarations", () => submitAerospaceDecision({ lock: true })));
  for (const cover of flow.cover) {
    const item = document.createElement("p");
    item.textContent = cardNames[cover.card] + " | " + cover.remaining + " available";
    aerospacePanel.append(item);
  }
  for (const incoming of flow.incoming) {
    const row = document.createElement("div");
    const title = document.createElement("p");
    title.textContent = incoming.attacker + " declared " + incoming.name + ".";
    row.append(title);
    for (const cover of flow.cover.filter(option => option.remaining > 0)) {
      const tn = cover.card === "LIGHT_AIR_COVER" ? incoming.lightTarget : incoming.heavyTarget;
      row.append(action("Assign " + cardNames[cover.card] + " (" + tn + "+)", () => submitAerospaceDecision({
        attackId: incoming.id, cover: cover.card, id: crypto.randomUUID()
      })));
    }
    aerospacePanel.append(row);
  }
  if (flow.canFinishDefense) aerospacePanel.append(action("Finish interceptions", () => submitAerospaceDecision({})));
}

async function submitAerospaceDecision(decision) {
  if (aerospacePending) return;
  const gameId = state.gameId;
  aerospacePending = true;
  supportError.textContent = "";
  drawHostedAerospace();
  try {
    const response = await fetch("/api/strikes/aerospace-decision", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId, round: state.snapshot.round, ...decision })
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error);
    if (state.gameId === gameId) await poll();
  } catch (error) {
    supportError.textContent = error.message;
  } finally {
    aerospacePending = false;
    if (supportDialog.open) drawHostedAerospace();
  }
}

function renderArtillerySpotters() {
  const spotters = state.artillerySpotters ?? [];
  artillerySpotters.hidden = !spotters.length;
  const signature = JSON.stringify([state.gameId, spotters]);
  if (signature === spotterViewKey) return;
  spotterViewKey = signature;
  artillerySpotters.replaceChildren();
  for (const spotter of spotters) {
    if (spotter.spot) {
      const row = document.createElement("p");
      row.textContent = spotter.name + " spotting " + label(spotter.spot.x, spotter.spot.y);
      artillerySpotters.append(row);
      continue;
    }
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = "Spot artillery with " + spotter.name;
    button.addEventListener("click", () => {
      designationMode = airTargeting = strikeTargeting = strafeTargeting = mineTargeting = false;
      targetingAssetArtillery = undefined;
      targetingSpotter = spotter.unit;
      supportDialog.close();
      message = "Choose a hex the spotter can see.";
      render();
    });
    artillerySpotters.append(button);
  }
}

async function submitAssetTag(unit, target) {
  if (tagPending) return;
  tagPending = true;
  supportError.textContent = "";
  renderTagOptions();
  try {
    const response = await fetch("/api/strikes/tag", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId: state.gameId, round: state.snapshot.round, unit, target })
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error);
    await poll();
  } catch (error) {
    supportError.textContent = error.message;
  } finally {
    tagPending = false;
    if (supportDialog.open) renderTagOptions();
  }
}

function renderTagOptions() {
  const options = state.assetTag ?? [];
  tagPanel.hidden = !options.length;
  const signature = JSON.stringify([state.gameId, options, tagPending]);
  if (signature === tagViewKey) return;
  tagViewKey = signature;
  tagPanel.replaceChildren();
  const heading = document.createElement("h3");
  heading.textContent = "TAG";
  tagPanel.append(heading);
  for (const option of options) {
    const row = document.createElement("div");
    const name = document.createElement("p");
    name.textContent = option.name + (option.result
      ? option.result.needed ? " | " + (option.result.hit ? "Designated" : "Missed")
        + " (" + option.result.roll + " vs " + option.result.needed + ")" : " | Passed"
      : "");
    row.append(name);
    for (const [id, needed] of Object.entries(option.targets)) {
      const unit = state.snapshot.units.find(candidate => candidate.id === Number(id));
      if (!unit) continue;
      const button = document.createElement("button");
      button.type = "button";
      button.textContent = unit.name + " (" + needed + "+)";
      button.disabled = tagPending;
      button.addEventListener("click", () => submitAssetTag(option.unit, unit.id));
      row.append(button);
    }
    if (!option.result) {
      const pass = document.createElement("button");
      pass.type = "button";
      pass.textContent = "Pass TAG";
      pass.disabled = tagPending;
      pass.addEventListener("click", () => submitAssetTag(option.unit, null));
      row.append(pass);
    }
    tagPanel.append(row);
  }
}

const mineClearControls = document.querySelector("#mine-clear-controls");
const mineClearWeapon = document.querySelector("#mine-clear-weapon");
const mineClearSubmit = document.querySelector("#mine-clear-submit");
let mineClearView;
let mineClearPending = false;

function renderMineClear() {
  const options = state.mineClear ?? [];
  mineClearControls.hidden = !options.length;
  mineClearSubmit.disabled = mineClearPending || state.hostedAerospace?.blocksFire || state.assetTagPending;
  mineClearWeapon.disabled = mineClearPending;
  const key = JSON.stringify([state.gameId, options]);
  if (mineClearView === key) return;
  mineClearView = key;
  mineClearWeapon.replaceChildren(...options.map((choice, index) =>
    new Option(choice.unitName + " ? " + choice.name + " ? " + label(choice.hex.x, choice.hex.y)
      + " (" + choice.targetNumber + "+)", index)));
}

mineClearSubmit.addEventListener("click", async () => {
  const choice = state.mineClear?.[Number(mineClearWeapon.value)];
  if (!choice || mineClearPending) return;
  mineClearPending = true;
  supportError.textContent = "";
  renderMineClear();
  const { unit, weapon, ammo, hex } = choice;
  try {
    const response = await fetch("/api/strikes/mine-clear", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId: state.gameId, round: state.snapshot.round, unit, weapon, ammo, hex })
    });
    const reply = await response.json();
    if (!response.ok) throw new Error(reply.error);
    await poll();
  } catch (error) {
    supportError.textContent = error.message;
  } finally {
    mineClearPending = false;
    if (supportDialog.open) renderMineClear();
  }
});

const assetArtilleryPanel = document.querySelector("#asset-artillery");
let assetArtilleryView;

function renderAssetArtillery() {
  const guns = state.assetArtillery ?? [];
  assetArtilleryPanel.hidden = !guns.length;
  const blocked = Boolean(state.hostedAerospace?.blocksFire || state.assetTagPending);
  const key = JSON.stringify([state.gameId, guns, blocked]);
  if (assetArtilleryView === key) return;
  assetArtilleryView = key;
  assetArtilleryPanel.replaceChildren(...guns.map(gun => {
    const button = document.createElement("button");
    button.type = "button";
    button.textContent = gun.name + " - " + (gun.structure ? gun.artillery : "Aim " + gun.artillery);
    button.disabled = blocked || !gun.legal.length;
    button.addEventListener("click", () => {
      designationMode = airTargeting = strikeTargeting = strafeTargeting = mineTargeting = false;
      targetingSpotter = undefined;
      targetingAssetArtillery = gun;
      supportDialog.close();
      message = gun.structure ? "Choose a highlighted structure." : "Choose a highlighted hex for on-board artillery.";
      render();
    });
    return button;
  }));
}

const popupControls = document.querySelector("#popup-controls");
let popupView;

function renderPopups() {
  const popups = state.popups ?? [];
  popupControls.hidden = !popups.length;
  const key = JSON.stringify([state.gameId, popups]);
  if (popupView === key) return;
  popupView = key;
  popupControls.replaceChildren(...popups.map(popup => {
    const row = document.createElement("p");
    if (!popup.hex) {
      row.textContent = popup.name + " ? Choose a replacement hex ";
      const choice = document.createElement("select");
      choice.setAttribute("aria-label", "Replacement hex");
      choice.replaceChildren(...popup.relocation.map((hex, index) => new Option(label(hex.x, hex.y), index)));
      const confirm = document.createElement("button");
      confirm.type = "button";
      confirm.textContent = "Reserve hex";
      confirm.disabled = !popup.relocation.length;
      confirm.addEventListener("click", async () => {
        confirm.disabled = true;
        try {
          const response = await fetch("/api/popup", {
            method: "POST", headers: { "Content-Type": "application/json" },
            body: JSON.stringify({ gameId: state.gameId, round: state.snapshot.round, unit: popup.unit,
              relocation: popup.relocation[Number(choice.value)] })
          });
          const reply = await response.json();
          if (!response.ok) throw new Error(reply.error);
          await poll();
        } catch (error) {
          supportError.textContent = error.message;
          confirm.disabled = false;
        }
      });
      row.append(choice, confirm);
      return row;
    }
    row.textContent = popup.name + " - " + label(popup.hex.x, popup.hex.y) + " - "
      + (popup.underground ? "Underground" : "Emerged") + " ";
    const button = document.createElement("button");
    button.type = "button";
    button.disabled = popup.pending != null || (popup.underground ? !popup.canReveal : !popup.canHide);
    button.textContent = popup.pending == null ? (popup.underground ? "Emerge at End Phase" : "Retract at End Phase") : "Order queued";
    button.addEventListener("click", async () => {
      button.disabled = true;
      supportError.textContent = "";
      try {
        const response = await fetch("/api/popup", {
          method: "POST", headers: { "Content-Type": "application/json" },
          body: JSON.stringify({ gameId: state.gameId, round: state.snapshot.round, unit: popup.unit, reveal: popup.underground })
        });
        const reply = await response.json();
        if (!response.ok) throw new Error(reply.error);
        button.textContent = "Order queued";
        await poll();
      } catch (error) {
        supportError.textContent = error.message;
        button.disabled = false;
      }
    });
    row.append(button);
    return row;
  }));
}

const displacementPanel = document.querySelector("#vehicle-displacement");
const displacementSite = document.querySelector("#displacement-site");
const displacementConfirm = document.querySelector("#confirm-displacement");
let displacementKey;

function renderDisplacement() {
  const choice = state.displacement;
  displacementPanel.hidden = !choice;
  const key = JSON.stringify([state.gameId, state.snapshot.round, choice]);
  if (key === displacementKey) return;
  displacementKey = key;
  if (!choice) return;
  document.querySelector("#displacement-prompt").textContent =
    "A fallen ?Mech occupies " + label(choice.origin.x, choice.origin.y) + ". Choose an adjacent hex for " + choice.name + ".";
  displacementSite.replaceChildren(...choice.destinations.map((hex, index) => new Option(label(hex.x, hex.y), index)));
  displacementConfirm.disabled = !choice.destinations.length;
}

displacementConfirm.addEventListener("click", async () => {
  const choice = state.displacement;
  if (!choice) return;
  const destination = choice.destinations[Number(displacementSite.value)];
  if (!destination) return;
  displacementConfirm.disabled = true;
  supportError.textContent = "";
  try {
    const response = await fetch("/api/displace-vehicle", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({gameId: state.gameId, round: state.snapshot.round, unit: choice.unit,
        origin: choice.origin, destination})
    });
    const reply = await response.json();
    if (!response.ok) throw new Error(reply.error);
    await poll();
    if (!state.displacement) supportDialog.close();
  } catch (error) {
    supportError.textContent = error.message;
  } finally {
    displacementConfirm.disabled = false;
  }
});

function renderSupportInventory() {
  renderDisplacement();
  renderPopups();
  renderAssetArtillery();
  renderMineClear();
  renderTagOptions();
  renderArtillerySpotters();
  drawHostedAerospace();
  const artillery = state.artillery;
  const setup = artillery?.setupRequired;
  artilleryPicker.hidden = !state.artilleryCards;
  if (state.artilleryCards) {
    const cards = state.artilleryCards;
    const signature = JSON.stringify(cards.map(c => [c.name,c.available,c.arrivalRound,c.setupRequired]));
    if (artilleryPicker.dataset.signature !== signature) {
      artilleryPicker.dataset.signature = signature;
      artilleryPicker.replaceChildren(...cards.map(c => new Option("#" + (c.slot + 1) + " " + c.name
        + (c.setupRequired ? " / Set up" : c.available ? "" : c.arrivalRound != null ? " / Due " + c.arrivalRound : " / Spent"), c.slot)));
    }
    artilleryPicker.disabled = setup;
    artilleryPicker.value = artillery.slot;
  }
  const queued = strikeQueued?.gameId === state.gameId && strikeQueued.slot === artillery?.slot;
  const available = artillery?.available && !queued;
  const canDeclare = artillery?.canDeclare && !queued;
  const air = state.airStrike;
  const cover = state.airCover;
  supportIntercept.hidden = supportHoldCover.hidden = !cover?.incomingStrike;
  supportIntercept.disabled = supportHoldCover.disabled = coverPending;
  const airAvailable = air?.available && airQueuedGame !== state.gameId;
  supportMine.hidden = !state.minefield?.setupRequired;
  supportStrafe.hidden = !state.strafing?.canDeclare;
  supportCommitStrafe.hidden = !state.strafing?.canDeclare || !strafeDraft.length;
  supportCommitStrafe.disabled = strafePending;
  supportCancelSelection.hidden = !designationMode && !airTargeting && !strikeTargeting && !strafeTargeting && !mineTargeting && targetingSpotter == null && targetingAssetArtillery == null;
  supportAir.hidden = !airAvailable || !air?.canDeclare;
  supportAir.disabled = !air?.targets.length && !air?.structures.length;
  if (air) supportAir.textContent = "Declare " + air.name;
  const list = document.querySelector("#support-assets-list");
  const items = groundSupport().map(unit => unit.name);
  for (const mine of state.minefields ?? (state.minefield ? [state.minefield] : [])) {
    const hex = mine.knownHex;
    items.push(mine.name + (hex ? " | " + label(hex.x, hex.y) + " | " + mine.remaining + " groups"
      : " | Place before deployment"));
  }
  if (state.strafing) items.push("Strafing | " + state.strafing.remaining + " available"
    + (state.snapshot.phase === "FIRING" ? " | " + state.strafing.launchesLeft + " launches left this turn" : ""));
  if (cover) items.push(cover.name + " | " + (cover.available ? "1 available" : "Expended"));
  if (air) items.push(air.name + " | " + (airAvailable ? "1 available" : "Expended"));
  if (artillery) items.push(artillery.name + " | " + (available ? "1 available"
    : artillery.arrivalRound != null ? "Arrives round " + artillery.arrivalRound
    + (artillery.requiresTag ? " / TAG required that round" : "") : "Expended"));
  if (list.textContent !== items.join("")) {
    list.replaceChildren(...items.map(name => {
      const item = document.createElement("li");
      item.textContent = name;
      return item;
    }));
  }
  const status = state.assetTagPending && !state.assetTag?.some(option => !option.result) ? "Waiting for TAG declarations."
    : cover?.incomingStrike
    ? cover.incomingStrike + " incoming against " + cover.target + ". Intercept on " + cover.targetNumber + "+ or hold cover. Decide before committing fire."
    : setup ? designationHexes.size + " of " + state.artillery.quota + " artillery hexes selected. Confirm them before deploying."
    : state.hostedAerospace?.waiting && !state.hostedAerospace.lockRequired ? "Waiting for opposing attack declarations."
    : state.hostedAerospace?.canFinishDefense ? "Assign cover or finish interceptions to pass."
    : state.hostedAerospace?.blocksFire && !state.hostedAerospace.lockRequired ? "Waiting for interception choices."
    : canDeclare ? "Choose an impact hex for next round."
    : airAvailable && air.canDeclare && !air.targets.length && !air.structures.length ? "No eligible target for the air attack."
    : available || airAvailable && !air.canDeclare ? "Strike declaration opens during weapon attacks." : "";
  if (supportStatus.textContent !== status) supportStatus.textContent = status;
  supportSelect.hidden = !setup && !canDeclare;
  supportSelect.textContent = setup ? "Select hexes on map" : "Declare " + (artillery?.name ?? "artillery");
  supportConfirm.hidden = !setup;
  if (setup) supportConfirm.textContent = "Confirm " + artillery.quota + " hexes";
  supportConfirm.disabled = designationHexes.size !== artillery?.quota || supportConfirm.dataset.pending === "true";
}

strikeHud.addEventListener("click", () => {
  supportError.textContent = "";
  renderSupportInventory();
  supportDialog.showModal();
});
async function decideAirCover(intercept) {
  const gameId = state.gameId;
  const round = state.snapshot.round;
  coverPending = true;
  supportError.textContent = "";
  renderSupportInventory();
  try {
    const response = await fetch("/api/strikes/air-cover", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId, round, intercept })
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error);
    if (state.gameId !== gameId) return;
    state.airCover = { ...state.airCover, incomingStrike: null, available: !intercept };
    supportDialog.close();
    message = intercept ? "Air cover assigned. Interception resolves this round." : "Air cover held.";
    render();
  } catch (error) {
    supportError.textContent = error.message;
  } finally {
    coverPending = false;
    if (supportDialog.open) renderSupportInventory();
  }
}
supportIntercept.addEventListener("click", () => decideAirCover(true));
supportHoldCover.addEventListener("click", () => decideAirCover(false));
supportCancelSelection.addEventListener("click", () => {
  supportDialog.close();
  designationMode = airTargeting = strikeTargeting = strafeTargeting = mineTargeting = false;
  strafeDraft = [];
  targetingSpotter = targetingAssetArtillery = undefined;
  message = "";
  render();
});
supportMine.addEventListener("click", () => {
  supportDialog.close();
  mineTargeting = true;
  message = "Choose a land hex for your minefield.";
  render();
});
supportStrafe.addEventListener("click", () => {
  supportDialog.close();
  strafeTargeting = true;
  message = "Choose one to five consecutive hexes in a straight line. Open Support Assets to declare.";
  render();
});
supportCommitStrafe.addEventListener("click", async () => {
  strafePending = true;
  renderSupportInventory();
  supportError.textContent = "";
  const gameId = state.gameId;
  try {
    const response = await fetch("/api/strikes/strafing", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId, id: crypto.randomUUID(), round: state.snapshot.round, hexes: strafeDraft })
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error);
    if (state.gameId !== gameId) return;
    state.strafing = result;
    strafeTargeting = false;
    strafeDraft = [];
    supportDialog.close();
    message = "Strafing declared. It resolves this round.";
    render();
  } catch (error) {
    supportError.textContent = error.message;
  } finally {
    strafePending = false;
    if (supportDialog.open) renderSupportInventory();
  }
});
supportAir.addEventListener("click", () => {
  supportDialog.close();
  strikeTargeting = false;
  hostedAirCard = undefined;
  airTargeting = true;
  message = "Choose a highlighted target for " + state.airStrike.name + ".";
  render();
});
supportSelect.addEventListener("click", () => {
  supportDialog.close();
  airTargeting = false;
  if (state.artillery?.setupRequired) {
    designationMode = true;
    message = "Select " + state.artillery.quota + " unused artillery hexes, up to five per sheet. Open Support Assets to confirm.";
  } else if (state.artillery?.canDeclare) {
    strikeTargeting = true;
    message = "Choose an artillery target on the map.";
  }
  render();
});
supportConfirm.addEventListener("click", async () => {
  const gameId = state.gameId;
  supportConfirm.dataset.pending = "true";
  supportConfirm.disabled = true;
  supportError.textContent = "";
  try {
    const response = await fetch("/api/strikes/predesignate", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId, slot: state.artillery.slot, hexes: [...designationHexes.values()] })
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error);
    if (state.gameId !== gameId) return;
    if (state.artillery?.slot === result.slot) state.artillery = result;
    designationMode = false;
    designationHexes.clear();
    supportDialog.close();
    await poll();
    message = state.artillery?.setupRequired ? "Choose hexes for the next purchase in Support Assets." : "Artillery hexes confirmed.";
    render();
  } catch (error) {
    supportError.textContent = error.message;
  } finally {
    delete supportConfirm.dataset.pending;
    if (supportDialog.open) renderSupportInventory();
  }
});
strikeConfirm.addEventListener("click", async () => {
  const order = strikeDraft;
  if (!order) return;
  strikeConfirm.disabled = true;
  try {
    const air = strikeDraftIsAir;
    const mine = strikeDraftIsMine;
    const spot = strikeDraftIsSpot;
    const asset = order.assetArtillery;
    const endpoint = asset ? "asset-artillery" : spot ? "spot" : mine ? "minefield" : air ? "air" : "artillery";
    const response = await fetch("/api/strikes/" + endpoint, {
      method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(asset ? { gameId: order.gameId, round: order.round, unit: order.unit, x: order.x, y: order.y, structure: order.structure, roof: !!order.canTargetRoof && strikeLevelChoice.value === "roof" } : order)
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error);
    if (mine && state.gameId === order.gameId) state.minefield = result;
    else if (air && !order.card) airQueuedGame = order.gameId;
    else if (!air && !mine && !spot && !asset) strikeQueued = order;
    strikeDraft = undefined;
    strikeDialog.close();
    if (state.gameId === order.gameId) {
      message = asset ? (order.structure ? "Structure attack declared." : "On-board artillery declared. It resolves this round.") : spot ? "Artillery spotting assigned." : mine ? (result.setupRequired ? "Minefield placed. Choose the next minefield hex." : "Minefield placed. Deploy your units.")
        : air ? "Air attack declared. It resolves this round." : "Artillery Strike declared. It arrives next round.";
      if (spot && drawer === "weapons" && selected === order.unit && target != null) await chooseTarget(target);
      else render();
    }
  } catch (error) {
    strikeError.textContent = error.message;
  } finally {
    strikeConfirm.disabled = false;
  }
});
wpns.addEventListener("click", () => toggleDrawer("weapons"));
mvnt.addEventListener("click", () => toggleDrawer("movement"));
deployHud.addEventListener("click", () => {
  const unit = state.snapshot.deployments.find(unit => unit.id === selected);
  if (unit) beginDeployment(unit);
});
hideMovement.addEventListener("click", () => {
  movementControlsHidden = true;
  render();
  mvnt.focus({ preventScroll: true });
});
phys.addEventListener("click", () => toggleDrawer("physical"));
statusHud.addEventListener("click", () => toggleDrawer("status"));
closeWeapons.addEventListener("click", dismissDrawer);
weaponsPanel.addEventListener("keydown", event => {
  if (event.key === "Escape") { event.stopPropagation(); dismissDrawer(); }
});
function showReaction(request) {
  const dialog = document.querySelector("#point-blank");
  if (!request) {
    if (dialog.open) dialog.close();
    return;
  }
  if (dialog.dataset.token === request.token && (dialog.open || dialog.dataset.sent === request.token)) return;
  dialog.dataset.token = request.token;
  dialog.oncancel = event => event.preventDefault();
  const gameId = state.gameId;
  const [decline, fire] = dialog.querySelectorAll("button");
  const rows = dialog.querySelector("div");
  const error = dialog.querySelector("[role=alert]");
  error.textContent = "";
  const decision = Boolean(request.choices);
  dialog.querySelector("h2").textContent = request.title ?? "Point-blank reaction";
  decline.hidden = decision && !request.optional;
  fire.textContent = decision ? "Confirm selection" : "Fire selected";
  dialog.querySelector("p").textContent = decision
    ? (request.multiple ? "Select one or more responses." : "Select one response.")
    : request.attacker + " vs " + request.defender +
    (request.weapons.length ? " | Movement paused" : " | No legal shots");
  rows.replaceChildren();
  const selected = new Set();
  fire.disabled = true;
  decline.disabled = false;
  const options = decision ? request.choices.map((name, id) => ({ name, id })) : request.weapons;
  for (const weapon of options) {
    const row = document.createElement("label");
    const box = document.createElement("input");
    box.type = decision && !request.multiple ? "radio" : "checkbox";
    box.name = "response";
    box.onchange = () => {
      if (box.type === "radio") selected.clear();
      if (box.checked) selected.add(weapon.id); else selected.delete(weapon.id);
      fire.disabled = !selected.size;
    };
    row.append(box, decision ? " " + weapon.name : " " + weapon.name + " | " + weapon.roll + "+ | heat " + weapon.heat);
    rows.append(row);
  }
  async function answer(weapons) {
    for (const control of dialog.querySelectorAll("button,input")) control.disabled = true;
    try {
      const response = await fetch(decision ? "/api/decision" : "/api/reaction", { method: "POST", headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ gameId, token: request.token, [decision ? "choices" : "weapons"]: weapons }) });
      if (!response.ok) throw new Error((await response.json()).error);
      if (dialog.dataset.token === request.token) { dialog.dataset.sent = request.token; dialog.close(); }
    } catch (failure) {
      if (dialog.dataset.token !== request.token) return;
      error.textContent = failure.message;
      for (const control of dialog.querySelectorAll("button,input")) control.disabled = false;
      fire.disabled = !selected.size;
    }
  }
  decline.onclick = () => answer([]);
  fire.onclick = () => answer([...selected]);
  if (!dialog.open) dialog.showModal();
}

phasePass.addEventListener("click", async () => {
  if (!state?.snapshot.canPass || postingPhase) return;
  const { gameId, snapshot } = state;
  const orders = snapshot.preOrders;
  const extra = {};
  if (snapshot.mapOrders) {
    if (!await reviewMapOrders()) return;
    extra.unit = snapshot.mapOrders.unit;
    extra.placements = mapDraft;
  }
  if (snapshot.phase === "VICTORY_SETUP") {
    const dialog = document.querySelector("#pre-orders");
    dialog.querySelector("h2").textContent = "Mission objectives";
    const rows = dialog.querySelector(".assignments");
    rows.replaceChildren("Tap hexes on the map to add or remove objectives. Submit without markers to pass.");
    for (const point of objectiveDraft.values()) {
      const group = document.createElement("fieldset");
      const heading = document.createElement("legend");
      heading.textContent = label(point.x, point.y);
      group.append(heading);
      for (const key of ["radius", "points"]) {
        const row = document.createElement("label");
        const field = document.createElement("input");
        field.type = "number";
        field.required = true;
        field.min = 0;
        if (key === "radius") field.max = 2;
        field.value = point[key];
        field.oninput = () => { if (field.validity.valid) point[key] = Number(field.value); };
        row.append(key === "radius" ? "Control radius (0 to 2) " : "Victory points ", field);
        group.append(row);
      }
      rows.append(group);
    }
    dialog.returnValue = "";
    dialog.showModal();
    await new Promise(resolve => dialog.addEventListener("close", resolve, { once: true }));
    if (dialog.returnValue !== "commit" || state.gameId !== gameId || state.snapshot.phase !== snapshot.phase) return;
    extra.objectives = [...objectiveDraft.values()];
  }
  if (orders) {
    const dialog = document.querySelector("#pre-orders");
    dialog.querySelector("h2").textContent = snapshot.phase === "PREEND_DECLARATIONS" ? orders.name : orders.name + " #" + orders.unit;
    const rows = dialog.querySelector(".assignments");
    rows.replaceChildren();
    extra.unit = orders.unit;
    extra.ghosts = {};
    if (orders.hidden) {
      const label = document.createElement("label");
      const reveal = document.createElement("input");
      reveal.type = "checkbox";
      reveal.checked = extra.reveal = orders.revealing;
      reveal.onchange = () => { extra.reveal = reveal.checked; };
      label.append(reveal, snapshot.phase === "PREMOVEMENT" ? " Reveal for movement" : " Reveal for firing");
      rows.append(label);
    }
    extra.declarations = {};
    for (const order of orders.declarations ?? []) {
      const label = document.createElement("label");
      const select = document.createElement("select");
      select.add(new Option("No change", ""));
      for (const [value, text] of Object.entries(order.choices)) select.add(new Option(text, value));
      select.onchange = () => {
        if (select.value === "") delete extra.declarations[order.key];
        else extra.declarations[order.key] = select.value;
      };
      label.append(order.label, select);
      rows.append(label);
    }
    extra.buildings = {};
    for (const site of orders.buildings ?? []) {
      const group = document.createElement("fieldset");
      const title = document.createElement("legend");
      title.textContent = (site.defending ? "Defend " : "Attack ") + site.name;
      group.append(title);
      const add = (name, type) => {
        const label = document.createElement("label");
        const input = document.createElement("input");
        input.type = type;
        label.append(input, " " + name);
        group.append(label);
        return input;
      };
      const units = site.units.map(unit => [unit.id, add(unit.name, "checkbox")]);
      const crew = site.crew ? add("Crew (max " + site.crew + ")", "number") : null;
      if (crew) { crew.min = 0; crew.max = site.crew; crew.value = 0; }
      const withdraw = site.withdraw && add("Withdraw", "checkbox");
      group.oninput = () => {
        const leaving = Boolean(withdraw.checked);
        for (const [, input] of units) input.disabled = leaving;
        if (crew) crew.disabled = leaving;
        const selected = leaving ? [] : units.filter(([, input]) => input.checked).map(([id]) => id);
        const count = leaving ? 0 : Number(crew?.value || 0);
        if (selected.length || count || leaving) extra.buildings[site.id] = {units: selected, crew: count, withdraw: leaving};
        else delete extra.buildings[site.id];
      };
      rows.append(group);
    }
    extra.scans = {};
    for (const scanner of orders.scanners ?? []) {
      const label = document.createElement("label");
      const select = document.createElement("select");
      select.add(new Option("No change", ""));
      select.add(new Option("Scan hex", "hex"));
      if (scanner.pending) select.add(new Option("Withdraw scan", "withdraw"));
      for (const unit of snapshot.units) {
        if (unit.id !== scanner.id) select.add(new Option("Scan " + unit.name + " #" + unit.id, unit.id));
      }
      const xy = ["Column", "Row"].map(name => {
        const field = document.createElement("input");
        field.type = "number";
        field.min = 1;
        field.placeholder = name;
        field.setAttribute("aria-label", name);
        field.hidden = field.disabled = true;
        field.required = true;
        return field;
      });
      label.append("Scan order / " + scanner.name, select, ...xy);
      label.oninput = () => {
        for (const field of xy) field.hidden = field.disabled = select.value !== "hex";
        if (!select.value) delete extra.scans[scanner.id];
        else extra.scans[scanner.id] = select.value === "hex" ? {x: xy[0].value - 1, y: xy[1].value - 1}
          : select.value === "withdraw" ? {withdraw: true} : {target: Number(select.value)};
      };
      rows.append(label);
    }
    for (const device of orders.gear) {
      const label = document.createElement("label");
      const select = document.createElement("select");
      select.add(new Option("No ghost target", ""));
      for (const target of orders.targets) select.add(new Option(target.name, target.id));
      select.onchange = () => {
        if (select.value === "") delete extra.ghosts[device.id];
        else extra.ghosts[device.id] = Number(select.value);
      };
      label.append(device.name, select);
      rows.append(label);
    }
    dialog.returnValue = "";
    dialog.showModal();
    await new Promise(resolve => dialog.addEventListener("close", resolve, { once: true }));
    if (dialog.returnValue !== "commit" || state.gameId !== gameId || state.snapshot.preOrders?.unit !== orders.unit) return;
  }
  postingPhase = true;
  render();
  try {
    const response = await fetch("/api/phase-pass", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId, round: snapshot.round, phase: snapshot.phase, ...extra })
    });
    if (!response.ok) throw new Error((await response.json()).error);
  } catch (error) {
    if (state.gameId === gameId) message = error.message;
  } finally {
    postingPhase = false;
    render();
  }
});
reviewPhase.addEventListener("click", () => {
  const phase = phaseReportForReview();
  if (phase) openResults(phase);
});
cancelQueuedMove.addEventListener("click", async () => {
  cancelQueuedMove.disabled = true;
  try {
    const response = await fetch("/api/moves/cancel", {
      method: "POST", headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ gameId: state.gameId, id: pending })
    });
    if (!response.ok) message = (await response.json()).error;
  } catch (error) {
    message = error.message;
  } finally {
    cancelQueuedMove.disabled = false;
    render();
  }
});
review.addEventListener("click", () => openResults("FIRING_REPORT"));
reviewPhysical.addEventListener("click", () => openResults("PHYSICAL_REPORT"));
results.addEventListener("close", async () => {
  if (!currentReport) return;
  const { gameId, phase, round } = currentReport;
  if (gameId !== state?.gameId || state.snapshot.phase !== phase || state.snapshot.round !== round) return;
  const order = state.phaseReports
    ? { gameId, report: phase, round }
    : { gameId, report: phase === "PHYSICAL_REPORT" ? "physical" : "firing" };
  try {
    const response = await fetch("/api/ready", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(order)
    });
    if (!response.ok) throw new Error("Report acknowledgement failed.");
  } catch (error) {
    if (state?.gameId === gameId) {
      message = "Could not advance the phase. Reopen the report to retry.";
      render();
    }
  }
});

if ("serviceWorker" in navigator) {
  navigator.serviceWorker.register("/sw.js").catch(console.warn);
}
const tacticalHud = createTacticalHud();
poll();
