window.ttcMaps = (() => {
  const dialog = document.querySelector("#map-preview");
  const title = document.querySelector("#map-preview-title");
  const status = document.querySelector("#map-preview-status");
  const canvas = document.querySelector("#map-preview-board");
  const editing = document.querySelector("#map-preview-orientation");
  const sheet = document.querySelector("#map-preview-sheet");
  const flipHorizontal = document.querySelector("#map-preview-horizontal");
  const flipVertical = document.querySelector("#map-preview-vertical");
  const rotate = document.querySelector("#map-preview-rotate");
  const save = document.querySelector("#map-preview-save");
  const close = document.querySelector("#map-preview-close");
  const upright = () => ({ horizontal: false, vertical: false });
  let draft;
  let shownMap;
  let saveLayout;
  const formatDialog = document.querySelector("#map-formats");
  const choices = [...formatDialog.querySelectorAll("button")].filter(button => button.value);
  let listRequest;
  let previewRequest;

  async function json(url, signal, body) {
    const response = await fetch(url, body ? {
      method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(body), signal
    } : { cache: "no-store", signal });
    const data = await response.json();
    if (!response.ok) throw new Error(data.error ?? "Could not load server boards.");
    return data;
  }

  async function fetchMaps() {
    for (;;) {
      const data = await json("/api/maps");
      if (!data.loading) return data;
      await new Promise(resolve => setTimeout(resolve, 700));
    }
  }

  function openPreview(layout, count, onSave) {
    draft = {
      ...layout,
      orientations: layout.boards.map((_, index) => ({ ...(layout.orientations?.[index] ?? upright()) }))
    };
    saveLayout = onSave;
    editing.hidden = !onSave;
    close.textContent = onSave ? "Cancel" : "Close";
    sheet.replaceChildren(...draft.boards.map((id, index) => {
      const name = id.split("/").at(-1);
      const row = Math.floor(index / draft.columns) + 1;
      const column = index % draft.columns + 1;
      return new Option(row + ", " + column + " - " + name, index);
    }));
    if (!dialog.open) dialog.showModal();
    preview(count);
  }

  function syncOrientationControls() {
    const selected = draft.orientations[Number(sheet.value)];
    flipHorizontal.setAttribute("aria-pressed", String(selected.horizontal));
    flipVertical.setAttribute("aria-pressed", String(selected.vertical));
    const canEdit = Boolean(saveLayout && shownMap?.ground);
    flipHorizontal.disabled = flipVertical.disabled = rotate.disabled = save.disabled = !canEdit;
  }

  async function preview(count) {
    previewRequest?.abort();
    const request = new AbortController();
    previewRequest = request;
    const layout = draft;
    shownMap = undefined;
    syncOrientationControls();
    title.textContent = "Map preview";
    status.dataset.count = count;
    status.textContent = "Loading board...";
    canvas.hidden = true;
    try {
      const singleUpright = layout.boards.length === 1 && !layout.orientations.some(o => o.horizontal || o.vertical);
      const map = singleUpright
        ? await json("/api/maps/preview?" + new URLSearchParams({ id: layout.boards[0] }), request.signal)
        : await json("/api/maps/preview", request.signal, layout);
      if (request.signal.aborted) return;
      shownMap = map;
      paintPreview();
      dialog.style.setProperty("--radar-ratio", canvas.width / canvas.height);
      title.textContent = map.name.split("/").at(-1);
      status.textContent = map.width + " x " + map.height + " hexes" + (count ? " | " + count : "")
        + (map.ground ? "" : " | Space-capable craft only.");
      canvas.hidden = false;
      syncOrientationControls();
    } catch (error) {
      if (!request.signal.aborted) status.textContent = error.message;
    }
  }

  dialog.addEventListener("close", () => {
    if (!dialog.open) previewRequest?.abort();
  });

  function sheetEdges() {
    const { width, height } = shownMap;
    const { columns, rows } = draft;
    const sheetWidth = shownMap.sheetWidth ?? width;
    const padding = columns > 1 ? (width - columns * sheetWidth) / (columns - 1) : 0;
    const xUnit = canvas.width / (width * 0.75 + 0.25);
    const yUnit = canvas.height / (height + 0.5);
    const x = [0];
    const y = [0];
    for (let column = 1; column < columns; column++) {
      x.push((0.75 * (column * (sheetWidth + padding) - padding / 2) + 0.125) * xUnit);
    }
    for (let row = 1; row < rows; row++) y.push((row * height / rows + 0.25) * yUnit);
    x.push(canvas.width);
    y.push(canvas.height);
    return { x, y };
  }

  function paintPreview() {
    if (!shownMap) return;
    window.paintRadarTerrain(canvas, shownMap);
    const { x, y } = sheetEdges();
    const context = canvas.getContext("2d");
    context.save();
    context.strokeStyle = "#e9daa8";
    context.lineWidth = 2;
    context.setLineDash([5, 4]);
    context.beginPath();
    for (const edge of x.slice(1, -1)) {
      context.moveTo(edge, 0);
      context.lineTo(edge, canvas.height);
    }
    for (const edge of y.slice(1, -1)) {
      context.moveTo(0, edge);
      context.lineTo(canvas.width, edge);
    }
    context.stroke();
    context.setLineDash([]);
    if (saveLayout) {
      const index = Number(sheet.value);
      const column = index % draft.columns;
      const row = Math.floor(index / draft.columns);
      context.strokeStyle = "#fff8d8";
      context.lineWidth = 3;
      context.strokeRect(x[column] + 2, y[row] + 2, x[column + 1] - x[column] - 4, y[row + 1] - y[row] - 4);
    }
    context.restore();
  }

  sheet.addEventListener("change", () => {
    syncOrientationControls();
    paintPreview();
  });

  canvas.addEventListener("click", event => {
    if (!saveLayout || !shownMap) return;
    const rect = canvas.getBoundingClientRect();
    const { x, y } = sheetEdges();
    const px = (event.clientX - rect.left) / rect.width * canvas.width;
    const py = (event.clientY - rect.top) / rect.height * canvas.height;
    const column = x.findIndex(edge => edge > px) - 1;
    const row = y.findIndex(edge => edge > py) - 1;
    if (column < 0 || row < 0) return;
    sheet.value = row * draft.columns + column;
    syncOrientationControls();
    paintPreview();
  });

  function flip(horizontal, vertical) {
    if (!saveLayout || !shownMap?.ground) return;
    const index = Number(sheet.value);
    const current = draft.orientations[index];
    draft.orientations[index] = {
      horizontal: current.horizontal !== horizontal,
      vertical: current.vertical !== vertical
    };
    preview(status.dataset.count);
  }

  flipHorizontal.addEventListener("click", () => flip(true, false));
  flipVertical.addEventListener("click", () => flip(false, true));
  rotate.addEventListener("click", () => flip(true, true));
  save.addEventListener("click", () => {
    if (!saveLayout || !shownMap?.ground) return;
    saveLayout(draft);
    dialog.close();
  });

  const countOf = (count, singular, plural = singular + "s") => count + " " + (count === 1 ? singular : plural);

  function equivalents(board, width = 16, height = 17) {
    if (!board) return null;
    if (board.width % width === 0 && board.height % height === 0) {
      return (board.width / width) * (board.height / height);
    }
    if (board.width % height === 0 && board.height % width === 0) {
      return (board.width / height) * (board.height / width);
    }
    return null;
  }

  function sizeShorthand(boards) {
    const board = boards[0];
    const sheets = equivalents(board);
    if (!board) return "";
    if (boards.every(entry => entry.format === "BattleMats")) {
      return sheets ? "1 BattleMat (" + countOf(sheets, "map sheet") + " equiv.)" : "1 BattleMat";
    }
    const mats = equivalents(board, 32, 17);
    if (boards.every(entry => entry.format === "Large format") && mats) {
      return countOf(mats, "BattleMat") + " equiv. (" + countOf(sheets, "map sheet") + ")";
    }
    if (sheets === 1 && boards.every(entry => entry.format === "Paper map sheets")) return "1 map sheet";
    return sheets ? countOf(sheets, "map sheet") + " equiv." : "1 board";
  }

  function layoutShorthand(boards) {
    const sheets = boards.map(board => equivalents(board));
    const total = sheets.every(value => value !== null) ? sheets.reduce((sum, value) => sum + value, 0) : null;
    const allMats = boards.every(board => board?.format === "BattleMats");
    const individualSheets = boards.every((board, i) => board?.format === "Paper map sheets" && sheets[i] === 1);
    const allLarge = boards.every(board => board?.format === "Large format");
    const mats = allLarge ? boards.map(board => equivalents(board, 32, 17)) : [];
    const parts = [countOf(boards.length, allMats ? "BattleMat" : individualSheets ? "map sheet"
      : allLarge ? "large-format board" : "board")];
    if (mats.length && mats.every(value => value !== null)) {
      parts.push(countOf(mats.reduce((sum, value) => sum + value, 0), "BattleMat") + " equiv.");
    }
    if (total && !individualSheets) parts.push(countOf(total, "map sheet") + " equiv.");
    return parts.join(" | ");
  }

  function picker(selector, changed) {
    const panel = document.querySelector(selector);
    const mode = panel.querySelector("[data-board-mode]");
    const options = panel.querySelector("[data-board-options]");
    const sheetFormat = panel.querySelector("[data-board-format]");
    const multiFields = panel.querySelectorAll("[data-multi-board]");
    const size = panel.querySelector("[data-board-size]");
    const columns = panel.querySelector("[data-board-columns]");
    const rows = panel.querySelector("[data-board-rows]");
    const grid = panel.querySelector("[data-board-sheets]");
    const first = grid.firstElementChild;
    const previewButton = panel.querySelector("[data-board-preview]");
    const feedback = panel.querySelector("[data-board-status]");
    const count = panel.querySelector("[data-board-count]");
    const formats = choices.map(button => button.value).filter(value => value !== "Multi-map");
    let list;
    let loading = false;
    let fixed;
    let fixedLabel;
    let arrangement;
    let multiColumns = 2;
    let multiRows = 1;
    const dimensions = board => board.width + " x " + board.height;
    const formatOf = board => board?.format ?? "Other boards";

    function sourceBoards() {
      if (!list || !mode.value) return [];
      const filter = mode.value === "Multi-map" ? sheetFormat.value : mode.value;
      return filter ? list.maps.filter(board => formatOf(board) === filter) : list.maps;
    }

    function layout() {
      if (fixed) return fixed;
      if (!arrangement) return undefined;
      const boards = [...grid.querySelectorAll("select")].map(select => select.value);
      return boards.length === arrangement.columns * arrangement.rows && boards.every(Boolean)
        ? {
            columns: arrangement.columns, rows: arrangement.rows, boards,
            orientations: boards.map((id, index) => id === arrangement.boards[index]
              ? arrangement.orientations?.[index] ?? upright() : upright())
          } : undefined;
    }

    function updateCount(current = layout()) {
      count.hidden = !current;
      count.textContent = current ? layoutShorthand(current.boards.map(id =>
        list?.maps.find(board => board.id === id))) : "";
    }

    function render() {
      const current = fixed ?? arrangement;
      const multi = fixed ? fixed.boards.length > 1 : mode.value === "Multi-map";
      options.hidden = !fixed && !current;
      for (const field of multiFields) field.hidden = !multi;
      if (current) {
        grid.style.setProperty("--board-columns", current.columns);
        columns.value = current.columns;
        rows.value = current.rows;
        const available = !fixed ? sourceBoards().filter(board => dimensions(board) === size.value) : [];
        const template = document.createDocumentFragment();
        for (const format of formats) {
          const group = document.createElement("optgroup");
          group.label = format;
          for (const board of available) {
            if (formatOf(board) === format) group.append(new Option(board.id, board.id));
          }
          if (group.children.length) template.append(group);
        }
        const labels = current.boards.map((id, index) => {
          const label = index === 0 ? first : document.createElement("label");
          const text = index === 0 ? label.querySelector("span") : document.createElement("span");
          const select = index === 0 ? label.querySelector("select") : document.createElement("select");
          text.textContent = multi
            ? "Board " + (Math.floor(index / current.columns) + 1) + ", " + (index % current.columns + 1) : "Map";
          select.replaceChildren(fixed ? new Option(current.boards.length === 1 && fixedLabel ? fixedLabel : id, id)
            : template.cloneNode(true));
          select.value = id;
          select.disabled = Boolean(fixed) || !available.length;
          const updateSelection = () => {
            if (fixed || arrangement.boards[index] === select.value) return;
            arrangement.boards[index] = select.value;
            arrangement.orientations[index] = upright();
            previewButton.disabled = !layout();
            updateCount();
            changed();
          };
          select.oninput = select.onchange = updateSelection;
          if (index !== 0) label.append(text, select);
          return label;
        });
        grid.replaceChildren(...labels);
      } else {
        grid.replaceChildren(first);
        first.querySelector("select").replaceChildren();
        first.querySelector("select").disabled = true;
      }
      mode.disabled = Boolean(fixed);
      mode.textContent = choices.find(button => button.value === mode.value)?.textContent ?? "Choose a format";
      size.disabled = Boolean(fixed) || !size.options.length;
      sheetFormat.disabled = columns.disabled = rows.disabled = Boolean(fixed);
      previewButton.disabled = !layout();
      updateCount();
      changed();
    }

    function resize(preferredId) {
      if (!size.value) {
        arrangement = undefined;
        render();
        return;
      }
      const width = mode.value === "Multi-map" ? multiColumns : 1;
      const height = mode.value === "Multi-map" ? multiRows : 1;
      const previous = layout() ?? arrangement;
      const available = sourceBoards().filter(board => dimensions(board) === size.value);
      const allowed = new Set(available.map(board => board.id));
      const fallback = allowed.has(previous?.boards[0]) ? previous.boards[0]
        : allowed.has(preferredId) ? preferredId : available[0]?.id;
      const boards = Array.from({ length: width * height }, (_, index) => {
        const x = index % width;
        const y = Math.floor(index / width);
        const old = previous && x < previous.columns && y < previous.rows
          ? previous.boards[y * previous.columns + x] : undefined;
        return allowed.has(old) ? old : fallback;
      });
      const orientations = boards.map((id, index) => {
        const x = index % width;
        const y = Math.floor(index / width);
        const oldIndex = previous && y * previous.columns + x;
        return previous && x < previous.columns && y < previous.rows && id === previous.boards[oldIndex]
          ? previous.orientations?.[oldIndex] ?? upright() : upright();
      });
      arrangement = { columns: width, rows: height, boards, orientations };
      render();
    }

    function chooseFormat() {
      const available = sourceBoards();
      const preferred = available.find(board => board.id === arrangement?.boards[0])
        ?? available.find(board => dimensions(board) === size.value)
        ?? available.find(board => board.id === list.defaultMap) ?? available[0];
      const sizes = [...new Set(available.map(dimensions))];
      sizes.sort((a, b) => a.localeCompare(b, undefined, { numeric: true }));
      size.replaceChildren(...sizes.map(value => {
        const label = sizeShorthand(available.filter(board => dimensions(board) === value));
        return new Option(value + " | " + label, value);
      }));
      if (preferred) size.value = dimensions(preferred);
      if (mode.value) options.open = true;
      resize(preferred?.id);
    }

    mode.addEventListener("click", () => {
      formatDialog.returnValue = "";
      for (const button of choices) {
        button.setAttribute("aria-pressed", String(button.value === mode.value));
        button.disabled = Boolean(list) && button.value !== "Multi-map"
          && !list.maps.some(board => formatOf(board) === button.value);
      }
      formatDialog.addEventListener("close", () => {
        if (!formatDialog.returnValue || fixed) return;
        mode.value = formatDialog.returnValue;
        if (list) chooseFormat();
        else {
          render();
          load();
        }
      }, { once: true });
      formatDialog.showModal();
    });
    sheetFormat.addEventListener("change", chooseFormat);
    size.addEventListener("change", () => resize());
    columns.addEventListener("change", () => { multiColumns = Number(columns.value); resize(); });
    rows.addEventListener("change", () => { multiRows = Number(rows.value); resize(); });
    previewButton.addEventListener("click", () => {
      const current = layout();
      if (current) {
        updateCount(current);
        openPreview(current, count.textContent, fixed ? undefined : saved => {
          arrangement = saved;
          render();
        });
      }
    });

    function showFixed() {
      const board = list?.maps.find(board => board.id === fixed.boards[0]);
      mode.value = fixed.boards.length > 1 ? "Multi-map" : formatOf(board);
      size.replaceChildren(...(board ? [new Option(dimensions(board) + " | " + sizeShorthand([board]), dimensions(board))] : []));
      options.open = true;
      render();
    }

    return {
      layout,
      setFixed(value, label) {
        const wasFixed = Boolean(fixed);
        fixed = value || undefined;
        fixedLabel = label;
        if (fixed) showFixed();
        else if (wasFixed) {
          mode.value = "";
          sheetFormat.value = "";
          size.replaceChildren();
          arrangement = undefined;
          render();
        } else render();
      },
      load
    };

    async function load() {
      if (list || loading) return;
      loading = true;
      feedback.textContent = "Loading server boards...";
      try {
        listRequest ??= fetchMaps();
        list = await listRequest;
        feedback.textContent = list.maps.length ? "" : "No boards are available on this server.";
        if (fixed) showFixed();
        else if (mode.value) chooseFormat();
        else render();
      } catch (error) {
        listRequest = undefined;
        feedback.textContent = "Could not load server boards. ";
        const retry = document.createElement("button");
        retry.type = "button";
        retry.textContent = "Retry maps";
        retry.addEventListener("click", load);
        feedback.append(retry);
      } finally {
        loading = false;
      }
    }
  }

  return { picker };
})();
