window.radarHexCenter = function (x, y, width, height) {
  return [(0.75 * x + 0.5) / width * 100, (y + 0.5 + (x % 2) * 0.5) / height * 100];
};

function drawRadarHex(context, x, y, halfWidth, halfHeight) {
  context.beginPath();
  context.moveTo(x - halfWidth, y);
  context.lineTo(x - halfWidth / 2, y - halfHeight);
  context.lineTo(x + halfWidth / 2, y - halfHeight);
  context.lineTo(x + halfWidth, y);
  context.lineTo(x + halfWidth / 2, y + halfHeight);
  context.lineTo(x - halfWidth / 2, y + halfHeight);
  context.closePath();
}

window.paintRadarTerrain = function (canvas, map, layout = window.radarHexCenter) {
  const context = canvas.getContext("2d");
  const width = map.width * 0.75 + 0.25;
  const height = map.height + 0.5;
  const terrainColors = {
    space: "#102039", clear: "#3c5140", woods: "#1f6441", water: "#284c70", road: "#817855", rough: "#62604a",
    building: "#697582", ice: "#9bb7be", vegetation: "#426f3d", magma: "#a65034"
  };
  const unitSize = Math.min(30, 1800 / Math.max(width, height));
  canvas.width = Math.round(width * unitSize);
  canvas.height = Math.round(height * unitSize * Math.sqrt(3) / 2);
  const point = (x, y) => {
    const [left, top] = layout(x, y, width, height);
    return [left * canvas.width / 100, top * canvas.height / 100];
  };
  const halfWidth = canvas.width / width / 2;
  const halfHeight = canvas.height / height / 2;
  context.fillStyle = "#111b17";
  context.fillRect(0, 0, canvas.width, canvas.height);
  for (let x = 0; x < map.width; x++) {
    for (let y = 0; y < map.height; y++) {
      const tile = map.terrain?.[x * map.height + y];
      drawRadarHex(context, ...point(x, y), halfWidth, halfHeight);
      context.fillStyle = terrainColors[tile?.terrain] ?? terrainColors.clear;
      context.fill();
      context.lineWidth = 1;
      context.strokeStyle = "#172820";
      context.stroke();
    }
  }
  return { point, halfWidth, halfHeight };
};

window.createRadar = function ({ snapshot, viewport, board, layout, center }) {
  const opener = document.querySelector("#radar-hud");
  const dialog = document.querySelector("#radar");
  const canvas = document.querySelector("#radar-map");
  const coordinate = document.querySelector("#radar-coordinate");
  const context = canvas.getContext("2d");
  const friendly = "#63bcff";
  const enemy = "#ff696b";
  let cursor;
  let lastFrame;

  function scale(map) {
    return { width: map.width * 0.75 + 0.25, height: map.height + 0.5 };
  }

  function findHex(map, left, top) {
    const { width, height } = scale(map);
    let closest;
    let distance = Infinity;
    for (let x = 0; x < map.width; x++) {
      for (let y = 0; y < map.height; y++) {
        const [cx, cy] = layout(x, y, width, height);
        const dx = (cx - left) * canvas.width;
        const dy = (cy - top) * canvas.height;
        const next = dx * dx + dy * dy;
        if (next < distance) {
          closest = { x, y };
          distance = next;
        }
      }
    }
    return closest;
  }

  function setCursor(hex) {
    cursor = hex;
    const label = (value) => String(value + 1).padStart(2, "0");
    coordinate.textContent = "Hex " + label(hex.x) + label(hex.y);
  }

  function drawUnit(x, y, unit) {
    context.beginPath();
    if (unit.friendly) context.arc(x, y, 6, 0, 2 * Math.PI);
    else {
      context.moveTo(x, y - 8);
      context.lineTo(x + 8, y);
      context.lineTo(x, y + 8);
      context.lineTo(x - 8, y);
      context.closePath();
    }
    context.fillStyle = unit.friendly ? friendly : enemy;
    context.strokeStyle = "#131c18";
    context.lineWidth = 2;
    context.fill();
    context.stroke();
  }

  function refresh() {
    if (!dialog.open) return;
    const map = snapshot();
    if (!map || !board.offsetWidth || !board.offsetHeight) return;
    const { width, height } = scale(map);
    const bounds = [
      (viewport.scrollLeft - board.offsetLeft) / board.offsetWidth,
      (viewport.scrollTop - board.offsetTop) / board.offsetHeight,
      Math.min(1, viewport.clientWidth / board.offsetWidth),
      Math.min(1, viewport.clientHeight / board.offsetHeight)
    ];
    const frame = JSON.stringify([width, height, map.terrain, map.units.map(({ x, y, friendly }) =>
      [x, y, friendly]), map.sensorContacts, bounds, cursor]);
    if (lastFrame === frame) return;
    lastFrame = frame;
    const { point, halfWidth, halfHeight } = window.paintRadarTerrain(canvas, map, layout);
    dialog.style.setProperty("--radar-ratio", canvas.width / canvas.height);
    context.strokeStyle = "#f3df9a";
    context.lineWidth = 2;
    context.strokeRect(bounds[0] * canvas.width + 1, bounds[1] * canvas.height + 1,
      Math.max(0, bounds[2] * canvas.width - 2), Math.max(0, bounds[3] * canvas.height - 2));
    for (const contact of map.sensorContacts ?? []) {
      const [x, y] = point(contact.x, contact.y);
      context.strokeStyle = "#ffcf63";
      context.lineWidth = 2;
      context.strokeRect(x - 4, y - 4, 8, 8);
    }
    for (const unit of map.units) drawUnit(...point(unit.x, unit.y), unit);
    if (cursor) {
      drawRadarHex(context, ...point(cursor.x, cursor.y), Math.max(1, halfWidth - 2), Math.max(1, halfHeight - 2));
      context.strokeStyle = "#fff8d8";
      context.stroke();
    }
  }

  function centerOn(hex) {
    const { width, height } = scale(snapshot());
    center(...layout(hex.x, hex.y, width, height));
    dialog.close();
  }

  opener.addEventListener("click", () => {
    const map = snapshot();
    if (!map || dialog.open) return;
    lastFrame = undefined;
    cursor = undefined;
    dialog.showModal();
    refresh();
    const left = (viewport.scrollLeft - board.offsetLeft + viewport.clientWidth / 2) * 100 / board.offsetWidth;
    const top = (viewport.scrollTop - board.offsetTop + viewport.clientHeight / 2) * 100 / board.offsetHeight;
    setCursor(findHex(map, left, top));
    refresh();
    canvas.focus({ preventScroll: true });
  });

  canvas.addEventListener("click", event => {
    const rect = canvas.getBoundingClientRect();
    const left = (event.clientX - rect.left) * 100 / rect.width;
    const top = (event.clientY - rect.top) * 100 / rect.height;
    centerOn(findHex(snapshot(), left, top));
  });
  canvas.addEventListener("keydown", event => {
    if (!cursor) return;
    if (event.key === "Enter" || event.key === " ") {
      event.preventDefault();
      centerOn(cursor);
      return;
    }
    const direction = { ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1] }[event.key];
    if (!direction) return;
    event.preventDefault();
    const map = snapshot();
    setCursor({
      x: Math.max(0, Math.min(map.width - 1, cursor.x + direction[0])),
      y: Math.max(0, Math.min(map.height - 1, cursor.y + direction[1]))
    });
    refresh();
  });
  return { refresh, close: () => { if (dialog.open) dialog.close(); } };
};
