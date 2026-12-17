(() => {
  const setup = document.querySelector("#setup");
  const limit = document.querySelector("#setup-bv-limit");
  const limitStatus = document.querySelector("#force-limit-status");
  const supportBsp = document.querySelector("#support-bsp-limit");
  const supportQuote = document.querySelector("#support-quote");
  const supportResult = document.querySelector("#support-quote-result");
  const strikeShop = document.querySelector("#strike-shop");
  const strikeHiddenAir = document.querySelector("#strike-hidden-air");
  const strikeCard = document.querySelector("#strike-purchase-card");
  const strikeAdd = document.querySelector("#strike-purchase-add");
  const strikeList = document.querySelector("#strike-purchases");
  const strikePlan = [];
  let checkedQuote;
  let quoteAllowed = false;
  let quoting = false;
  const maps = window.ttcMaps.picker("#setup-map-picker", updateForce);
  const type = document.querySelector("#catalog-type");
  const filterButton = document.querySelector("#catalog-filter");
  const filterDialog = document.querySelector("#catalog-filters");
  const filterForm = document.querySelector("#catalog-filter-form");
  const filterPreview = document.querySelector("#filter-preview");
  const catalogCount = document.querySelector("#catalog-count");
  let filters = {};
  const search = document.querySelector("#catalog-search");
  const list = document.querySelector("#catalog-list");
  const details = document.querySelector("#catalog-details");
  const drop = document.querySelector("#force-drop");
  const forceList = document.querySelector("#force-list");
  const total = document.querySelector("#force-bv");
  const start = document.querySelector("#setup-start");
  const status = document.querySelector("#setup-status");

  const vehicleTypes = new Set(["Tank", "VTOL", "Naval"]);
  const catalogType = unit => vehicleTypes.has(unit.type) ? "Vehicle" : unit.type === "BattleArmor" ? "Battle Armor" : unit.type;
  let catalog;
  let hostedRoom;
  const opponent = document.querySelector("#practice-opponent");
  const botMode = document.querySelector("#princess-mode");
  const botOptions = document.querySelector("#princess-options");
  const consent = document.querySelector("#princess-consent");
  const botInput = name => document.querySelector("#princess-" + name);
  const assisted = () => !hostedRoom && ["ADVANCED", "SHADOW"].includes(botMode.value);
  const op = id => document.querySelector("#opfor-" + id);
  const source = op("source"), year = op("year"), count = op("count"), choice = op("choice");
  const rolling = () => !hostedRoom && botMode.value !== "RANGE" && source.value !== "fixed";
  const tableMode = () => source.value === "table";
  let ratRequest = 0, ratData, loadedYear;
  function opforOrder() {
    if (!rolling()) return null;
    return tableMode() ? { table: choice.value, count: count.valueAsNumber }
      : { faction: choice.value, year: year.valueAsNumber, count: count.valueAsNumber };
  }
  function showTables() {
    const previous = choice.value;
    const filter = op("filter").value.trim().toLowerCase();
    const entries = tableMode()
      ? ratData.tables.filter(name => name.toLowerCase().includes(filter)).map(name => [name, name])
      : Object.entries(ratData.factions).sort((a, b) => a[1].localeCompare(b[1]));
    choice.replaceChildren(...entries.map(([key, name]) => new Option(name, key)));
    const preferred = tableMode() ? "Clan Fox - BattleMeks" : "FS";
    if (entries.some(([key]) => key === previous)) choice.value = previous;
    else if (entries.some(([key]) => key === preferred)) choice.value = preferred;
    op("status").textContent = entries.length
      ? "Rolled at match start. The BV limit applies to each side. Repeats are possible."
      : "No matching tables. Try a different search or year.";
    updateForce();
  }
  async function refreshTables() {
    const requestId = ++ratRequest;
    op("retry").hidden = true;
    if (!rolling()) return;
    const requestedYear = tableMode() ? 3052 : year.valueAsNumber;
    if (ratData && loadedYear === requestedYear) return showTables();
    choice.replaceChildren();
    if (!tableMode() && !year.validity.valid) {
      op("status").textContent = "Choose a year from 2000 to 3200.";
      return;
    }
    op("status").textContent = "Loading MegaMek assignment tables?";
    try {
      for (let attempt = 0; attempt < 90; attempt++) {
        const data = await request("/api/catalog/rats/" + requestedYear);
        if (requestId !== ratRequest) return;
        if (!data.loading) {
          ratData = data;
          loadedYear = requestedYear;
          showTables();
          return;
        }
        await new Promise(resolve => setTimeout(resolve, 1000));
        if (requestId !== ratRequest) return;
      }
      throw new Error("MegaMek is still loading assignment tables.");
    } catch (error) {
      if (requestId !== ratRequest) return;
      op("status").textContent = error.message;
      op("retry").hidden = false;
    }
  }
  op("retry").addEventListener("click", refreshTables);
  function botOrder() {
    if (!assisted()) return { mode: botMode.value };
    return { mode: botMode.value, doctrine: botInput("doctrine").value,
      deadlineMs: botInput("deadline").valueAsNumber, calls: botInput("calls").valueAsNumber,
      tokens: botInput("tokens").valueAsNumber, commander: botInput("commander").checked, consent: consent.checked };
  }
  opponent.addEventListener("input", event => {
    if (event.target !== consent) consent.checked = false;
    if ([source, year, botMode].includes(event.target)) refreshTables();
    if (event.target === op("filter") && ratData && loadedYear === 3052) showTables();
    updateForce();
  });
  let restoreRoster;
  let loading = false;
  let starting = false;
  let practiceMinutes = 0;
  window.resetPracticeForm = () => {
    starting = false;
    setup.inert = false;
  };
  window.configurePublicPractice = seconds => {
    practiceMinutes = Math.ceil(seconds / 60);
    for (const mode of ["ADVANCED", "SHADOW"]) {
      botMode.querySelector('option[value="' + mode + '"]')?.remove();
    }
    botMode.value = "STANDARD";
    op("count").max = "4";
    botMode.dispatchEvent(new Event("input", { bubbles: true }));
  };
  let selected;
  let matching = [];
  const lobby = window.ttcLobby;
  const roster = [];
  let pointerDrag;

  function element(tag, text) {
    const node = document.createElement(tag);
    if (text !== undefined) node.textContent = text;
    return node;
  }

  async function request(url, payload, signal) {
    const response = await fetch(url, payload === undefined ? { cache: "no-store", signal } : {
      method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(payload)
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.error ?? "Setup request failed.");
    return result;
  }

  window.configureHostedRoster = function (room, saved) {
    if (hostedRoom?.code !== room?.code) {
      roster.length = 0;
      forceList.replaceChildren();
      strikePlan.length = 0;
      strikeHiddenAir.checked = false;
      restoreRoster = undefined;
    }
    const wasHosted = Boolean(hostedRoom);
    hostedRoom = room;
    document.querySelector("#lobby-mode").textContent = room ? "Match " + room.code : "Solo practice";
    if (wasHosted !== Boolean(room)) {
      selected = undefined;
      clearDetails();
      lobby.view("unit-browser", false);
    }
    opponent.hidden = Boolean(room);
    consent.checked = false;
    if (saved) {
      restoreRoster = saved;
      if (room) strikePlan.splice(0, strikePlan.length, ...room.strikes.map(id => catalog?.strikes.find(card => card.id === id)).filter(Boolean));
    }
    maps.setFixed(room?.layout ?? (room?.map ? { columns: 1, rows: 1, boards: [room.map] } : null), room?.mapName);
    limit.value = room?.bvLimit ?? "";
    limit.disabled = Boolean(room);
    if (room || wasHosted) supportBsp.value = room?.bspLimit ?? "";
    supportBsp.disabled = Boolean(room);
    start.textContent = room ? "Submit Force" : "Start deployment";
    if (catalog) restoreForce();
    for (const entry of roster) {
      for (const button of entry.skillControls?.querySelectorAll("[data-trait-editor]") ?? []) {
        button.hidden = !(button.dataset.traitEditor === "pilot" ? crewEditorEnabled() : traitEnabled("unit:"));
      }
      if (!room && Object.keys(entry.traits ?? {}).length) price(entry);
    }
    renderStrikeShop();
    updateForce();
  };

  function restoreForce() {
    if (!restoreRoster) return;
    const saved = restoreRoster;
    restoreRoster = undefined;
    roster.length = 0;
    forceList.replaceChildren();
    for (const entry of saved) {
      const unit = catalog.units.find(candidate => candidate.id === entry.id);
      if (unit) addUnit(unit, entry);
    }
  }

  window.showPregame = function (visible) {
    setup.hidden = !visible;
    if (visible) maps.load();
    if (!visible || catalog || loading) return;
    loading = true;
    loadCatalog();
  };

  async function loadCatalog() {
    list.textContent = "Loading units...";
    window.ttcStartup?.catalogPending();
    status.textContent = "Loading MegaMek’s unit catalog…";
    try {
      const data = await request("/api/catalog");
      if (data.loading) {
        setTimeout(loadCatalog, 1000);
        return;
      }
      catalog = data;
      const techBases = new Set(data.units.map(unit => unit.techBase).filter(Boolean));
      for (const base of [...techBases].sort()) filterForm.elements.techBase.add(new Option(base, base));
      const eras = new Set([...data.units].sort((a, b) => a.year - b.year).map(unit => unit.era).filter(Boolean));
      for (const era of eras) filterForm.elements.era.add(new Option(era, era));
      filterButton.disabled = false;
      botInput("provider").textContent = data.princessModel
        ? "Self-hosted gateway / " + data.princessModel
        : "Gateway not configured. Standard Princess will play.";
      renderStrikeShop();
      for (const name of [...new Set(catalog.units.map(catalogType))].sort()) {
        type.add(new Option(name, name));
      }
      if ([...type.options].some(option => option.value === "Mek")) type.value = "Mek";
      renderCatalog();
      restoreForce();
      updateForce();
      window.ttcStartup?.ready();
    } catch (error) {
      window.ttcStartup?.failed("Unit catalog unavailable. Retrying?");
      loading = false;
      const retry = element("button", "Retry catalog");
      retry.addEventListener("click", () => { loading = true; loadCatalog(); });
      list.replaceChildren(element("p", error.message), retry);
      status.textContent = error.message;
    }
  }

  function filteredUnits(criteria) {
    const query = search.value.trim().toLowerCase();
    return catalog.units.filter(unit => catalogType(unit) === type.value && unit.name.toLowerCase().includes(query)
      && (!criteria.minTons || unit.tons >= criteria.minTons)
      && (!criteria.maxTons || unit.tons <= criteria.maxTons)
      && (!criteria.minBV || unit.bv >= criteria.minBV)
      && (!criteria.maxBV || unit.bv <= criteria.maxBV)
      && (!criteria.techBase || unit.techBase === criteria.techBase)
      && (!criteria.era || unit.era === criteria.era)
      && (!criteria.year || unit.year > 0 && unit.year <= criteria.year)
      && (!criteria.omni || unit.omni));
  }

  function matchCount(count) {
    return count + (count === 1 ? " matching unit" : " matching units");
  }

  function previewFilters() {
    const fields = filterForm.elements;
    for (const suffix of ["Tons", "BV"]) {
      const min = fields["min" + suffix].valueAsNumber;
      const max = fields["max" + suffix];
      max.setCustomValidity(min > max.valueAsNumber ? "Maximum must be at least the minimum." : "");
    }
    const draft = Object.fromEntries([...new FormData(filterForm)].filter(([, value]) => value !== ""));
    filterPreview.textContent = filterForm.checkValidity()
      ? matchCount(filteredUnits(draft).length) : "Check the highlighted values.";
    return draft;
  }

  filterButton.addEventListener("click", () => {
    filterForm.reset();
    for (const [name, value] of Object.entries(filters)) {
      const field = filterForm.elements[name];
      if (field.type === "checkbox") field.checked = true;
      else field.value = value;
    }
    previewFilters();
    filterDialog.showModal();
  });
  filterForm.addEventListener("input", previewFilters);
  filterForm.addEventListener("submit", event => {
    event.preventDefault();
    filters = previewFilters();
    filterDialog.close();
    renderCatalog();
  });
  document.querySelector("#filter-cancel").addEventListener("click", () => filterDialog.close());
  document.querySelector("#filter-clear").addEventListener("click", () => {
    filters = {};
    filterDialog.close();
    renderCatalog();
  });

  function renderCatalog() {
    if (!catalog) return;
    matching = filteredUnits(filters);
    const active = Object.keys(filters).length > 0;
    filterButton.classList.toggle("active", active);
    filterButton.textContent = active ? "Filter (on)" : "Filter";
    catalogCount.textContent = matchCount(matching.length);
    if (selected != null && !matching.some(unit => unit.id === selected)) {
      selected = undefined;
      clearDetails();
    }
    visibleRows.clear();
    list.replaceChildren();
    list.scrollTop = 0;
    if (matching.length) {
      const spacer = element("div");
      spacer.style.height = matching.length * rowHeight + "px";
      list.append(spacer);
      appendUnits();
    }
    else list.textContent = "No matching units.";
  }

  // Window the catalog without replacing the focused or dragged row on scroll.
  const rowHeight = 72;
  const visibleRows = new Map();
  function appendUnits() {
    if (!matching.length) return;
    const first = Math.max(0, Math.floor(list.scrollTop / rowHeight) - 5);
    const end = Math.min(matching.length, first + Math.ceil(list.clientHeight / rowHeight) + 12);
    for (const [index, button] of visibleRows) {
      if ((index < first || index >= end) && button !== document.activeElement) {
        button.remove();
        visibleRows.delete(index);
      }
    }
    for (let index = first; index < end; index++) {
      if (visibleRows.has(index)) continue;
      const unit = matching[index];
      const button = element("button");
      button.type = "button";
      button.style.top = index * rowHeight + "px";
      button.style.height = rowHeight + "px";
      button.draggable = !unit.supportAsset;
      button.setAttribute("aria-pressed", String(unit.id === selected));
      button.dataset.catalogUnit = unit.id;
      const label = element("span");
      label.append(element("b", unit.name), element("small",
        [unit.tons == null ? null : unit.tons + " t", catalogType(unit)].filter(Boolean).join(" / ")));
      button.title = unit.name;
      button.append(lobby.sprite(unit), label);
      if (unit.bv != null) {
        const price = element("b", unit.bv.toLocaleString());
        price.className = "tail";
        price.append(element("small", "BV"));
        button.append(price);
      }
      button.addEventListener("click", () => inspect(unit));
      button.addEventListener("dragstart", event => {
        event.dataTransfer.effectAllowed = "copy";
        event.dataTransfer.setData("application/x-megamek-unit", String(unit.id));
      });
      visibleRows.set(index, button);
      list.insertBefore(button, visibleRows.get(index + 1) ?? null);
    }
  }
  new ResizeObserver(appendUnits).observe(list);
  list.addEventListener("scroll", appendUnits);
  list.addEventListener("keydown", event => {
    const step = { ArrowDown: 1, ArrowUp: -1, Home: -Infinity, End: Infinity }[event.key];
    if (!step || !matching.length) return;
    event.preventDefault();
    const index = [...visibleRows].find(([, node]) => node === event.target)?.[0] ?? -1;
    const next = Math.max(0, Math.min(matching.length - 1, index + step));
    if (!visibleRows.has(next)) list.scrollTop = next * rowHeight;
    appendUnits();
    visibleRows.get(next)?.focus();
  });

  let inspection;
  const actions = document.querySelector("#unit-actions");
  function clearDetails() {
    inspection?.abort();
    actions.hidden = true;
    actions.replaceChildren();
    const blank = element("div");
    blank.className = "hero blank";
    const scope = element("div");
    scope.className = "scope";
    blank.append(scope, element("span", "Select a unit to inspect it."));
    details.replaceChildren(blank);
  }

  clearDetails();

  async function inspect(unit) {
    clearDetails();
    inspection = new AbortController();
    const { signal } = inspection;
    selected = unit.id;
    lobby.view("unit-view");
    for (const button of visibleRows.values()) {
      button.setAttribute("aria-pressed", String(Number(button.dataset.catalogUnit) === selected));
    }
    details.scrollTop = 0;
    const pending = element("div", "Loading " + unit.name + "...");
    pending.className = "hero";
    details.replaceChildren(pending);
    try {
      const item = await request("/api/catalog/" + unit.id, undefined, signal);
      if (signal.aborted) return;
      const hero = lobby.hero(unit, item);
      details.replaceChildren(hero);
      lobby.paint();
      if (unit.supportAsset) {
        const stats = element("dl");
        stats.className = "support-stats";
        for (const [label, value] of [
          ["Movement", item.movement], ["Range", item.range], ["Damage", item.damage],
          ["Destroy check", item.destroyCheck], ["Threshold", item.threshold], ["Specials", item.specials || "None"]
        ]) stats.append(element("dt", label), element("dd", String(value ?? "\u2014")));
        const profiles = element("ul");
        for (const profile of item.profiles) {
          profiles.append(element("li", profile.grade + " | Skill " + profile.target + " | " + profile.bsp + " BSP | " + profile.bv + " BV"));
        }
        details.append(stats, profiles, element("p", unit.supportPlayable
          ? "Available for deployment." : "This asset is available for force planning."));
        if (hostedRoom && !unit.supportPlayable) return;
      } else {
        hero.title = "Drag to Your force";
        enablePointerDrag(hero, unit);
        const metrics = element("div");
        metrics.className = "metrics";
        for (const [label, value] of [["Mass", item.tons == null ? null : item.tons + " t"],
            ["Armor", item.armor], ["Base BV", item.bv?.toLocaleString()]]) {
          const metric = element("div");
          metric.append(element("small", label), element("b", value ?? "\u2014"));
          metrics.append(metric);
        }
        const weapons = element("details");
        weapons.open = true;
        weapons.append(element("summary", "Weapons"));
        for (const weapon of item.weapons) weapons.append(element("p", weapon));
        if (!item.weapons.length) weapons.append(element("p", "None"));
        const armor = element("details");
        const table = element("table");
        const header = table.createTHead().insertRow();
        for (const label of ["Location", "Front", "Rear"]) header.append(element("th", label));
        const rows = table.createTBody();
        for (const location of item.locations) {
          const row = rows.insertRow();
          for (const value of [location.name, location.front?.original ?? "\u2014", location.rear?.original ?? "\u2014"]) {
            row.append(element("td", String(value)));
          }
        }
        armor.append(element("summary", "Armor by location"), table);
        details.append(metrics, weapons, armor);
      }
      const add = element("button", unit.supportAsset ? "Add to support plan" : "Add to force");
      add.type = "button";
      add.addEventListener("click", () => addUnit(unit));
      actions.replaceChildren(add);
      actions.hidden = false;
    } catch (error) {
      if (signal.aborted) return;
      const retry = element("button", "Retry");
      retry.addEventListener("click", () => inspect(unit));
      details.replaceChildren(element("p", error.message), retry);
    }
  }

  function enablePointerDrag(source, unit) {
    source.draggable = false;
    source.classList.add("unit-drag-source");
    source.addEventListener("pointerdown", event => {
      if (!event.isPrimary || event.button !== 0 || pointerDrag || starting) return;
      pointerDrag = {
        source, unit, pointer: event.pointerId,
        startX: event.clientX, startY: event.clientY,
        x: event.clientX, y: event.clientY
      };
      source.setPointerCapture(event.pointerId);
    });
  }

  function overForce(drag) {
    return drop.contains(document.elementFromPoint(drag.x, drag.y));
  }

  function trackDrag(drag) {
    if (drag !== pointerDrag) return;
    const edge = 55;
    const bottom = document.documentElement.clientHeight;
    const below = Math.max(0, drag.y - bottom + edge);
    const above = Math.max(0, edge - drag.y);
    if (below || above) window.scrollBy(0, (below - above) / 4);
    drop.classList.toggle("drag-over", overForce(drag));
    drag.frame = requestAnimationFrame(() => trackDrag(drag));
  }

  window.addEventListener("pointermove", event => {
    const drag = pointerDrag;
    if (!drag || event.pointerId !== drag.pointer) return;
    drag.x = event.clientX;
    drag.y = event.clientY;
    if (!drag.preview) {
      if (Math.hypot(drag.x - drag.startX, drag.y - drag.startY) < 7) return;
      drag.preview = element("span", drag.unit.name);
      drag.preview.className = "unit-drag-preview";
      drag.preview.setAttribute("aria-hidden", "true");
      document.body.append(drag.preview);
      trackDrag(drag);
    }
    drag.preview.style.left = drag.x + "px";
    drag.preview.style.top = drag.y + "px";
  });

  function finishPointerDrag(event) {
    const drag = pointerDrag;
    if (!drag || event.pointerId !== drag.pointer) return;
    pointerDrag = undefined;
    if (!drag.preview) return;
    cancelAnimationFrame(drag.frame);
    drag.preview.remove();
    drop.classList.remove("drag-over");
    if (event.type === "pointerup" && overForce({ x: event.clientX, y: event.clientY })) {
      addUnit(drag.unit);
    }
  }

  window.addEventListener("pointerup", finishPointerDrag);
  window.addEventListener("pointercancel", finishPointerDrag);
  window.addEventListener("lostpointercapture", finishPointerDrag);

  function renderStrikeShop() {
    strikeShop.hidden = !catalog?.strikes?.length;
    if (strikeShop.hidden) return;
    const previous = strikeCard.value;
    strikeCard.replaceChildren();
    const groups = [
      ["Air attacks", ["AIR_ATTACK", "BLUFF"]],
      ["Air cover", ["AIR_COVER"]],
      ["Artillery", ["ARTILLERY"]],
      ["Minefields", ["MINEFIELD"]]
    ];
    for (const [name, kinds] of groups) {
      const group = element("optgroup");
      group.label = name;
      for (const card of catalog.strikes.filter(card => kinds.includes(card.kind))) {
        if (card.kind === "BLUFF" && (!strikeHiddenAir.checked || strikePlan.some(item => item.id === card.id))) continue;
        group.append(new Option(card.name + " | " + card.bsp + " BSP | " + card.bv + " BV", card.id));
      }
      if (group.childElementCount) strikeCard.append(group);
    }
    if ([...strikeCard.options].some(option => option.value === previous)) strikeCard.value = previous;
    strikeList.replaceChildren();
    for (const card of strikePlan) {
      const row = element("li", card.name + " | " + card.bsp + " BSP");
      const remove = element("button", "Remove");
      remove.type = "button";
      remove.setAttribute("aria-label", "Remove " + card.name);
      remove.addEventListener("click", () => {
        strikePlan.splice(strikePlan.indexOf(card), 1);
        renderStrikeShop();
        updateForce();
      });
      row.append(" ", remove);
      strikeList.append(row);
    }
  }

  strikeHiddenAir.addEventListener("change", () => {
    renderStrikeShop();
    updateForce();
  });
  strikeAdd.addEventListener("click", () => {
    const card = catalog?.strikes?.find(item => item.id === strikeCard.value);
    if (!card) return;
    strikePlan.push({ ...card });
    renderStrikeShop();
    updateForce();
  });

  let networkQuote;
  async function quoteNetworks(signature) {
    try {
      const result = await request("/api/setup/support-quote", { units: roster.map(wireUnit) });
      if (networkQuote?.signature !== signature) return;
      result.units.forEach((line, index) => {
        const entry = roster[index];
        if (!entry.supportAsset) {
          entry.bv = line.bv;
          entry.price.textContent = "BV " + line.bv;
        }
      });
      networkQuote.pending = false;
    } catch (error) {
      if (networkQuote?.signature !== signature) return;
      networkQuote = { signature, error: error.message };
    }
    updateForce();
  }

  function updateForce() {
    const loading = roster.some(unit => unit.loading);
    const linked = roster.some(unit => unit.network || unit.master != null);
    if (!linked && networkQuote) {
      networkQuote = undefined;
      for (const entry of roster) if (!entry.supportAsset && entry.baseBV != null && !entry.loading) {
        entry.bv = entry.baseBV;
        entry.price.textContent = "BV " + entry.bv;
      }
    }
    if (linked && !loading) {
      const signature = JSON.stringify(roster.map(wireUnit));
      if (signature !== networkQuote?.signature) {
        networkQuote = { signature, pending: true };
        quoteNetworks(signature);
      }
    }
    const pending = loading || !!networkQuote?.pending;
    const unsupported = roster.some(unit => unit.supportAsset
      ? !unit.supportPlayable : !(unit.deployable ?? unit.type === "Mek"));
    const airStrikes = strikePlan.filter(card => ["LIGHT_AIR_STRIKE", "HEAVY_AIR_STRIKE", "LIGHT_BOMBING", "HEAVY_BOMBING"].includes(card.id)).length;
    const cover = strikePlan.filter(card => ["LIGHT_AIR_COVER", "HEAVY_AIR_COVER"].includes(card.id)).length;
    const strafing = strikePlan.filter(card => card.id === "STRAFING").length;
    const mines = strikePlan.filter(card => card.kind === "MINEFIELD").length;
    const artillery = strikePlan.filter(card => card.kind === "ARTILLERY").length;
    const unsupportedStrikes = hostedRoom
      ? strafing + mines + airStrikes + cover + artillery !== strikePlan.length
      : airStrikes > 1 || cover > 1 || artillery + airStrikes + cover !== strikePlan.length;
    const planned = strikePlan.length > 0 || roster.some(unit => unit.supportAsset);
    const strikeBsp = strikePlan.reduce((sum, card) => sum + card.bsp, 0);
    const strikeBv = strikePlan.reduce((sum, card) => sum + card.bv, 0);
    const separate = supportBsp.value !== "";
    const bsp = strikeBsp + roster.reduce((sum, unit) => sum + (unit.bsp ?? 0), 0);
    const bv = (separate ? 0 : strikeBv) + roster.reduce((sum, unit) => sum + (separate && unit.supportAsset ? 0 : unit.bv), 0);
    supportQuote.hidden = !planned;
    supportQuote.disabled = quoting || pending || !supportBsp.validity.valid || !limit.validity.valid;
    supportResult.hidden = !planned || checkedQuote !== JSON.stringify(supportQuoteOrder());
    const invalid = !limit.validity.valid;
    const cap = limit.value === "" ? null : Number(limit.value);
    const over = cap !== null && bv > cap;
    document.querySelector("#assigned-count").textContent = roster.length;
    total.textContent = pending ? "Updating total BV..." : (planned && supportResult.hidden ? "Estimated BV " : "Total BV ")
      + bv.toLocaleString() + (cap && !invalid ? " / " + cap.toLocaleString() : "");
    const meter = document.querySelector("#bv-meter");
    meter.hidden = !cap || invalid || pending;
    meter.max = cap || 1;
    meter.value = bv;
    meter.classList.toggle("over", over);
    const bspTotal = document.querySelector("#bsp-total");
    bspTotal.hidden = !planned;
    bspTotal.textContent = bsp + " BSP" + (separate ? " / " + supportBsp.value : " (included in BV)");
    limitStatus.classList.toggle("over", over || invalid);
    limitStatus.hidden = cap === null && !invalid;
    limitStatus.textContent = invalid ? "Enter a positive whole-number BV limit."
      : pending ? "Force limit " + cap + " BV"
      : over ? bv - cap + " BV over the limit" : cap - bv + " BV remaining";
    const approved = !planned || !quoting && !supportResult.hidden && quoteAllowed;
    op("options").hidden = botMode.value === "RANGE";
    op("roll").hidden = !rolling();
    op("era").hidden = tableMode();
    op("search").hidden = !tableMode();
    op("label").textContent = tableMode() ? "Table" : "Faction";
    const invalidRoll = rolling() && (!choice.value || !count.validity.valid ||
      (!tableMode() && (!year.validity.valid || year.valueAsNumber !== loadedYear)));
    botOptions.hidden = !assisted();
    const invalidBot = assisted() && (!consent.checked ||
      [...botOptions.querySelectorAll("input")].some(field => !field.validity.valid));
    const practiceLimit = practiceMinutes && !hostedRoom && (roster.length > 4 || rolling() && Number(op("count").value) > 4);
    start.disabled = !!practiceLimit || !!networkQuote?.error || invalidRoll || invalidBot || starting || pending || unsupported || unsupportedStrikes || !approved
      || !roster.length || !maps.layout() || invalid || (!planned && over)
      || !supportBsp.validity.valid
      || roster.some(unit => unit.failed);
    status.textContent = practiceLimit ? "Public practice supports up to four units per side."
      : networkQuote?.error ? networkQuote.error : invalidRoll ? "Choose an assignment table and 1 to " + count.max + " opposing BattleMeks."
      : invalidBot ? "Check the inference limits and authorize this match."
      : unsupported ? "Remove units that are unavailable for deployment."
      : unsupportedStrikes ? hostedRoom ? "Hosted play supports aerospace Strikes, artillery purchases, and minefields." : "Solo Practice supports one air attack, one Air Cover card, and artillery purchases."
      : !approved ? "Check the support purchase before starting."
      : !supportBsp.validity.valid ? "Enter a positive whole-number BSP cap."
      : roster.some(unit => unit.failed) ? "Check the failed unit price before deploying."
      : !roster.length ? "Add a unit to your force."
      : !maps.layout() ? "Select a map to deploy."
      : cover ? "Air Cover adds one opposing practice air strike."
      : practiceMinutes && !hostedRoom ? "Private practice ends after " + practiceMinutes + " minutes without input." : "";
    const target = invalidRoll ? choice : invalidBot ? consent : unsupported ? forceList
      : unsupportedStrikes ? strikeShop : !approved ? supportQuote : !supportBsp.validity.valid ? supportBsp
      : !roster.length ? list : !maps.layout() ? setup.querySelector("[data-board-mode]") : null;
    if (target && status.textContent) {
      const link = element("a", status.textContent);
      link.href = "#" + (target.id || "setup-map-picker");
      link.addEventListener("click", event => {
        event.preventDefault();
        if (target === list) lobby.view("unit-browser");
        if (target === strikeShop) strikeShop.open = true;
        target.scrollIntoView({ block: "center" });
        (target === forceList ? target.querySelector("summary") : target)?.focus({ preventScroll: true });
      });
      status.replaceChildren(link);
    }
  }

  function supportQuoteOrder() {
    return {
      units: roster.map(wireUnit),
      strikes: strikePlan.map(card => card.id),
      hiddenAerospace: strikeHiddenAir.checked,
      bvLimit: limit.value === "" ? null : Number(limit.value),
      bspLimit: supportBsp.value === "" ? null : Number(supportBsp.value)
    };
  }

  supportBsp.addEventListener("input", updateForce);
  supportQuote.addEventListener("click", async () => {
    const order = supportQuoteOrder();
    const signature = JSON.stringify(order);
    quoting = true;
    updateForce();
    try {
      const quote = await request("/api/setup/support-quote", order);
      if (signature !== JSON.stringify(supportQuoteOrder())) return;
      checkedQuote = signature;
      quoteAllowed = !quote.overBudget;
      supportResult.textContent = "Checked force: " + quote.bv + " BV | " + quote.bsp + " BSP"
        + (quote.overBudget ? " | Over budget" : " | Within budget");
      quote.units.forEach((line, index) => {
        if (!line.support) return;
        const entry = roster[index];
        entry.bv = line.bv;
        entry.bsp = line.support.bsp;
        entry.price.textContent = line.support.bsp + " BSP | " + line.bv + " BV";
      });
    } catch (error) {
      if (signature === JSON.stringify(supportQuoteOrder())) {
        checkedQuote = signature;
        quoteAllowed = false;
        supportResult.textContent = error.message;
      }
    } finally {
      quoting = false;
      updateForce();
    }
  });

  const traitsDialog = document.querySelector("#unit-traits");
  const traitSearch = document.querySelector("#trait-search");
  const traitGroup = document.querySelector("#trait-group");
  const traitList = document.querySelector("#trait-list");
  const traitCount = document.querySelector("#trait-count");
  const traitSave = document.querySelector("#trait-save");
  const traitReset = document.querySelector("#trait-reset");
  const traitActive = document.querySelector("#trait-active");
  const traitError = document.querySelector("#trait-error");
  let editor;

  function isPilotTrait(key) {
    return /^(spa|edge|implant):/.test(key);
  }

  function pilotCaption() {
    return traitEnabled("edge:") || traitEnabled("implant:") ? "Pilot options" : "Pilot SPAs";
  }

  function crewEditorEnabled() {
    return ["spa:", "edge:", "implant:"].some(traitEnabled);
  }

  function traitEnabled(key) {
    const rules = hostedRoom ? hostedRoom.optionalRules : window.ttcLauncher.preferences.optionalRules;
    if (key.startsWith("edge:")) return rules?.includes("EDGE");
    if (key.startsWith("implant:")) return rules?.includes("IMPLANTS") || rules?.includes("TRACK_IMPLANTS");
    return rules?.includes(key.startsWith("spa:") ? "PILOT_SPAS" : "QUIRKS");
  }

  function rosterTraits(entry) {
    return Object.fromEntries(Object.entries(entry.traits ?? {}).filter(([key]) => traitEnabled(key)));
  }

  function traitSummary() {
    const { rows, draft } = editor;
    const total = rows.filter(row => {
      const value = draft[row.key] ?? row.initial;
      return value !== "false" && value !== "" && value !== "0";
    }).length;
    traitCount.textContent = total + " selected";
    traitReset.disabled = !rows.some(row => row.key in draft);
  }

  function renderTraits() {
    const { rows, draft } = editor;
    const query = traitSearch.value.trim().toLowerCase();
    traitList.replaceChildren();
    let heading;
    for (const row of rows) {
      if (traitGroup.value && traitGroup.value !== row.group) continue;
      const value = draft[row.key] ?? row.initial;
      if (traitActive.checked && (!value || value === "false" || value === "0")) continue;
      if (query && ![row.name, row.group, row.description, ...row.choices].join(" ").toLowerCase().includes(query)) continue;
      if (heading !== row.group) {
        heading = row.group;
        traitList.append(element("h3", heading));
      }
      const label = element("label");
      const text = element("span");
      text.append(element("strong", row.name));
      if (row.description) text.append(element("small", row.description));
      const field = element(row.choices.length ? "select" : "input");
      field.dataset.trait = row.key;
      field.setAttribute("aria-label", row.name);
      if (row.choices.length) {
        field.add(new Option("None", ""));
        for (const choice of row.choices) field.add(new Option(choice, choice));
        field.value = value;
      } else if (row.key === "edge:edge") {
        field.type = "number";
        field.min = "0";
        field.value = value;
      } else if (row.key === "unit:obsolete") {
        field.type = "text";
        field.placeholder = "Years, e.g. 2850,3050";
        field.value = value;
      } else {
        field.type = "checkbox";
        field.checked = value === "true";
      }
      field.oninput = () => {
        const next = field.type === "checkbox" ? String(field.checked) : field.value;
        if (next === row.initial) delete draft[row.key];
        else draft[row.key] = next;
        traitError.textContent = "";
        traitSummary();
      };
      label.append(text, field);
      traitList.append(label);
    }
    if (!heading) traitList.append(element("p", "No matching options."));
    traitList.scrollTop = 0;
    traitSummary();
  }

  async function editTraits(entry, pilot) {
    const session = editor = { entry, draft: rosterTraits(entry), rows: [] };
    document.querySelector("#trait-title").textContent = (pilot ? pilotCaption() : "Quirks") + " / " + entry.name;
    traitSearch.value = traitCount.textContent = traitError.textContent = "";
    traitActive.checked = false;
    traitGroup.replaceChildren(new Option("All groups", ""));
    traitList.inert = false;
    traitList.replaceChildren("Loading MegaMek options...");
    traitSave.disabled = traitReset.disabled = true;
    traitsDialog.showModal();
    try {
      const choices = await request("/api/setup/traits", { id: entry.id });
      if (editor !== session) return;
      session.rows = choices.filter(t => isPilotTrait(t.key) === pilot && traitEnabled(t.key));
      const groups = new Map();
      for (const row of session.rows) {
        if (!groups.has(row.group)) groups.set(row.group, []);
        groups.get(row.group).push(row);
      }
      session.rows = [...groups.values()].flatMap(group => group.sort((a,b) => a.name.localeCompare(b.name)));
      for (const group of groups.keys()) traitGroup.add(new Option(group, group));
      traitGroup.hidden = groups.size < 2;
      traitSave.disabled = !session.rows.length;
      renderTraits();
    } catch (error) {
      if (session === editor) traitList.replaceChildren(error.message);
    }
  }

  traitSearch.oninput = traitGroup.onchange = traitActive.onchange = renderTraits;
  traitsDialog.onclose = () => { editor = undefined; };
  document.querySelector("#trait-cancel").onclick = () => traitsDialog.close();
  traitReset.onclick = () => {
    for (const row of editor.rows) delete editor.draft[row.key];
    renderTraits();
  };
  traitSave.onclick = async () => {
    const session = editor;
    const { entry, draft } = session;
    const traits = { ...draft };
    traitSave.disabled = true;
    traitList.inert = true;
    traitReset.disabled = true;
    try {
      await request("/api/setup/bv", { ...wireUnit(entry), traits });
      if (editor !== session || !roster.includes(entry)) return;
      entry.traits = traits;
      traitsDialog.close();
      price(entry);
    } catch (error) {
      if (session !== editor) return;
      traitError.textContent = error.message;
      traitList.inert = false;
      traitSave.disabled = false;
      traitSummary();
    }
  };

  function skills(entry) {
    const controls = element("div");
    controls.className = "force-skills";
    if (entry.supportAsset) {
      const label = element("label", "Crew grade");
      const select = element("select");
      select.add(new Option("Regular", "REGULAR"));
      if (entry.supportVeteran) select.add(new Option("Veteran", "VETERAN"));
      select.value = entry.supportGrade;
      select.addEventListener("change", () => {
        entry.supportGrade = select.value;
        price(entry);
      });
      label.append(select);
      controls.append(label);
      return controls;
    }
    entry.skillControls = controls;
    for (const [name, key] of [["Piloting", "piloting"], ["Gunnery", "gunnery"]]) {
      const label = element("label", name);
      const select = element("select");
      for (let skill = 0; skill <= catalog.maxSkill; skill++) select.add(new Option(String(skill), String(skill)));
      select.value = entry[key];
      select.addEventListener("change", () => {
        entry[key] = Number(select.value);
        price(entry);
      });
      label.append(select);
      controls.append(label);
    }
    return controls;
  }

  let nextInstance = 0;
  const paintDialog = document.querySelector("#unit-paint");
  const paintControl = name => paintDialog.querySelector("#paint-" + name);
  const patterns = paintControl("patterns"), colors = paintControl("colors");
  const angle = paintControl("angle"), scale = paintControl("scale");
  let library, painting, paintKey, previewTimer;

  function spriteUrl(entry, paint) {
    return paint ? "/catalog-sprite/" + entry.id + "?" + new URLSearchParams({
      paint: paint.key, angle: paint.angle, scale: paint.scale
    }) : entry.originalSprite;
  }

  function paintChoice() {
    return paintKey ? { key: paintKey, angle: Number(angle.value), scale: Number(scale.value) } : undefined;
  }

  function paintLabel(key) {
    if (!key) return "Default artwork";
    return key.replace(/\.(png|gif|jpe?g)$/i, "").replaceAll("_", " ").replaceAll("/", " / ");
  }

  function previewPaint() {
    const solid = Object.hasOwn(library.colors, paintKey);
    angle.disabled = scale.disabled = !paintKey || solid;
    angle.nextElementSibling.value = angle.value + "\u00b0";
    scale.nextElementSibling.value = scale.value * 10 + "%";
    paintControl("current").textContent = paintLabel(paintKey);
    for (const button of colors.children) button.setAttribute("aria-pressed", String(button.value === paintKey));
    patterns.value = paintKey ?? "";
    clearTimeout(previewTimer);
    previewTimer = setTimeout(() => {
      if (painting) paintControl("preview").src = spriteUrl(painting, paintChoice());
    }, 80);
  }

  function filterPaint() {
    const terms = paintControl("search").value.toLowerCase().split(/\s+/);
    const options = library.patterns.filter(key => terms.every(word => key.toLowerCase().includes(word)));
    patterns.replaceChildren(...options.map(key => new Option(paintLabel(key), key)));
    if (!options.length) patterns.add(new Option("No matching patterns", ""));
    patterns.disabled = !options.length;
    patterns.value = paintKey ?? "";
  }

  async function editPaint(entry) {
    painting = entry;
    paintControl("name").textContent = entry.name;
    paintControl("current").textContent = "Loading paint options...";
    paintControl("preview").src = entry.thumbnail.src;
    paintControl("search").value = "";
    paintControl("save").disabled = paintControl("all").disabled = true;
    paintDialog.showModal();
    try {
      library ??= await request("/api/catalog/paint");
      if (painting !== entry) return;
      if (!colors.childElementCount) for (const [key, hex] of Object.entries(library.colors)) {
        const button = element("button");
        button.type = "button";
        button.value = key;
        button.style.background = hex;
        button.title = paintLabel(key);
        button.setAttribute("aria-label", button.title);
        button.onclick = () => { paintKey = key; previewPaint(); };
        colors.append(button);
      }
      paintKey = entry.paint?.key;
      angle.value = entry.paint?.angle ?? 0;
      scale.value = entry.paint?.scale ?? 10;
      filterPaint();
      previewPaint();
      paintControl("save").disabled = false;
      paintControl("all").disabled = roster.length < 2;
    } catch (error) { paintControl("current").textContent = error.message; }
  }

  function applyPaint(all) {
    if (!roster.includes(painting) || starting) return;
    for (const entry of all ? roster : [painting]) {
      entry.paint = paintChoice();
      entry.thumbnail.src = spriteUrl(entry, entry.paint);
      entry.paintButton.title = paintLabel(entry.paint?.key);
    }
    paintDialog.close();
    updateForce();
  }

  paintControl("search").oninput = () => { if (library) filterPaint(); };
  patterns.onchange = () => { paintKey = patterns.value; previewPaint(); };
  angle.oninput = scale.oninput = () => { if (library) previewPaint(); };
  paintControl("reset").onclick = () => {
    if (!library) return;
    paintKey = undefined;
    angle.value = 0;
    scale.value = 10;
    previewPaint();
  };
  paintControl("save").onclick = () => applyPaint(false);
  paintControl("all").onclick = () => applyPaint(true);
  paintControl("cancel").onclick = () => paintDialog.close();
  paintDialog.onclose = () => { clearTimeout(previewTimer); painting = undefined; };

  function addUnit(unit, saved) {
    if (starting || unit.supportAsset && hostedRoom && !unit.supportPlayable) return;
    if (roster.length >= 12) {
      lobby.view("force-drop");
      status.textContent = "Your force can contain up to 12 units.";
      return;
    }
    const entry = { ...unit, traits: saved?.traits ?? {}, startMode: saved?.startMode, ejection: saved?.ejection, altitude: saved?.altitude, velocity: saved?.velocity, master: saved?.master ?? null, network: saved?.network ?? 0, deployRound: saved?.deployRound ?? 0, hidden: !!saved?.hidden, piloting: saved?.piloting ?? 5, gunnery: saved?.gunnery ?? 4, revision: 0 };
    if (unit.supportAsset) entry.supportGrade = "REGULAR";
    const row = element("li");
    row.dataset.instance = ++nextInstance;
    const accordion = element("details");
    accordion.name = "force-roster";
    const summary = element("summary");
    entry.skillNote = element("span");
    entry.skillNote.className = "force-skill-note";
    const label = element("span");
    label.append(element("strong", unit.name), entry.skillNote);
    entry.price = element("span");
    entry.price.className = "tail";
    entry.thumbnail = lobby.sprite(unit);
    entry.originalSprite = entry.thumbnail.src;
    entry.paint = saved?.paint;
    entry.thumbnail.src = spriteUrl(entry, entry.paint);
    summary.append(entry.thumbnail, label, entry.price);
    const remove = element("button", "\u00d7");
    remove.type = "button";
    remove.setAttribute("aria-label", "Remove " + unit.name);
    remove.addEventListener("click", () => {
      if (starting) return;
      const index = roster.indexOf(entry);
      roster.splice(index, 1);
      for (const other of roster) {
        if (other.master === index) other.master = null;
        else if (other.master > index) other.master--;
      }
      refreshMasters();
      row.remove();
      updateForce();
    });
    const controls = skills(entry);
    const timing = element("label", "Deploy");
    const delay = element("select");
    delay.add(new Option("Start of game", 0));
    for (let n = 1; n <= 40; n++) delay.add(new Option("After round " + n, n));
    delay.value = entry.deployRound;
    delay.onchange = () => { entry.deployRound = Number(delay.value); updateForce(); };
    timing.append(delay);
    controls.append(timing);
    entry.paintButton = element("button", "Paint");
    entry.paintButton.type = "button";
    entry.paintButton.title = paintLabel(entry.paint?.key);
    entry.paintButton.setAttribute("aria-haspopup", "dialog");
    entry.paintButton.onclick = () => editPaint(entry);
    controls.append(entry.paintButton);
    const optional = hostedRoom ? hostedRoom.optionalRules : window.ttcLauncher.preferences.optionalRules;
    if (!entry.supportAsset && optional?.includes("HIDDEN")) {
      const hidden = element("input");
      hidden.type = "checkbox";
      hidden.checked = entry.hidden;
      hidden.onchange = () => { entry.hidden = hidden.checked; updateForce(); };
      const label = element("label", "Deploy hidden");
      label.append(hidden);
      controls.append(label);
    } else entry.hidden = false;
    if (!entry.supportAsset) {
      for (const [pilot, caption] of [[true, "Pilot SPAs"], [false, "Quirks"]]) {
        const button = element("button", caption);
        button.type = "button";
        button.setAttribute("aria-haspopup", "dialog");
        button.dataset.traitEditor = pilot ? "pilot" : "quirks";
        button.hidden = !(pilot ? crewEditorEnabled() : traitEnabled("unit:"));
        button.onclick = () => editTraits(entry, pilot);
        controls.append(button);
      }
    }
    accordion.append(summary, controls);
    row.append(accordion, remove);
    roster.push(entry);
    forceList.append(row);
    price(entry);
    if (!saved) {
      lobby.view("force-drop");
      const scroller = document.querySelector("#force-scroll");
      scroller.scrollTop += Math.max(0, row.getBoundingClientRect().bottom - scroller.getBoundingClientRect().bottom);
    }
  }

  function wireUnit(entry) {
    const { id, piloting, gunnery, supportGrade, startMode, deployRound, hidden, network, master, altitude, velocity, ejection } = entry;
    const traits = rosterTraits(entry);
    return { id, piloting, gunnery, supportGrade, startMode, deployRound, hidden, network, master, altitude, velocity, ejection, paint: entry.paint, traits: Object.keys(traits).length ? traits : undefined };
  }

  function refreshMasters() {
    for (const entry of roster) {
      if (!entry.masterSelect) continue;
      const select = entry.masterSelect;
      select.replaceChildren(new Option(entry.c3 === "Master" ? "Lance master" : "Unlinked", ""));
      roster.forEach((master, index) => {
        if (master.c3 === "Master") select.add(new Option(master === entry ? "Company master" :
          "#" + (index + 1) + " " + master.name, index));
      });
      select.value = entry.master ?? "";
    }
  }

  async function price(entry) {
    entry.skillNote.textContent = entry.supportAsset ? (entry.supportGrade === "VETERAN" ? "Veteran" : "Regular")
      : "P/G " + entry.piloting + "/" + entry.gunnery;
    for (const button of entry.skillControls?.querySelectorAll("[data-trait-editor]") ?? []) {
      const pilot = button.dataset.traitEditor === "pilot";
      const count = Object.keys(rosterTraits(entry)).filter(key => isPilotTrait(key) === pilot).length;
      button.textContent = (pilot ? pilotCaption() : "Quirks") + (count ? " (" + count + " edited)" : "");
    }
    const revision = ++entry.revision;
    entry.loading = true;
    entry.failed = false;
    entry.price.textContent = "Updating BV…";
    updateForce();
    try {
      const result = await request("/api/setup/bv", wireUnit(entry));
      if (revision !== entry.revision) return;
      if (result.ejection?.length && entry.skillControls && !entry.ejectionControls) {
        const group = element("details");
        group.append(element("summary", "Auto-ejection"));
        const rules = hostedRoom ? hostedRoom.optionalRules : window.ttcLauncher.preferences.optionalRules;
        const fields = [["automatic", "Automatic ejection"]];
        if (rules?.includes("CONDITIONAL_EJECTION")) fields.push(["ammo", "Ammo explosion"], ["engine", "Engine destruction"],
          ["torso", "Center torso destroyed"], ["head", "Head hit"]);
        const values = { ...result.ejection[0], ...entry.ejection };
        const refresh = () => {
          for (const box of group.querySelectorAll("input")) box.disabled = box.name !== "automatic" && !values.automatic;
        };
        for (const [name, title] of fields) {
          const row = element("label", title);
          const box = element("input");
          box.type = "checkbox";
          box.name = name;
          box.checked = values[name];
          box.onchange = () => {
            values[name] = box.checked;
            entry.ejection = { ...values };
            refresh();
            updateForce();
          };
          row.append(box);
          group.append(row);
        }
        refresh();
        entry.ejectionControls = group;
        entry.skillControls.append(group);
      }
      if (result.forms?.length && entry.skillControls && !entry.formSelect) {
        const label = element("label", "Deploy as");
        const select = element("select");
        for (const form of result.forms) select.add(new Option(form.name, form.id));
        select.value = entry.startMode ?? result.forms[0].id;
        select.addEventListener("change", () => {
          entry.startMode = Number(select.value);
          entry.altitude = entry.velocity = undefined;
          entry.flightControls?.remove();
          entry.flightControls = undefined;
          price(entry);
        });
        label.append(select);
        entry.skillControls.append(label);
        entry.formSelect = select;
      }
      if (result.flight?.length && entry.skillControls && !entry.flightControls) {
        const controls = element("div");
        controls.className = "force-skills";
        const [height, velocity, maximum] = result.flight;
        for (const [key, name, value, max] of [["altitude", "Altitude", height, 10], ["velocity", "Velocity", velocity, maximum]]) {
          const label = element("label", name);
          const select = element("select");
          select.name = key;
          for (let i = 0; i <= max; i++) select.add(new Option(key === "altitude" && !i ? "Landed" : i, i));
          select.value = entry[key] ?? value;
          select.onchange = () => {
            entry[key] = Number(select.value);
            if (key === "altitude") {
              const speed = controls.querySelector("[name=velocity]");
              if (!entry.altitude) { entry.velocity = 0; speed.value = 0; }
              speed.disabled = !entry.altitude;
            }
            price(entry);
          };
          select.disabled = key === "velocity" && height === 0;
          label.append(select);
          controls.append(label);
        }
        entry.flightControls = controls;
        entry.skillControls.append(controls);
      }
      if (result.c3 && entry.skillControls && !entry.masterSelect) {
        entry.c3 = result.c3;
        const label = element("label", "C3 " + entry.c3);
        const select = document.createElement("select");
        select.onchange = () => { entry.master = select.value === "" ? null : Number(select.value); updateForce(); };
        label.append(select);
        entry.skillControls.append(label);
        entry.masterSelect = select;
        refreshMasters();
      }
      if (result.networkType && entry.skillControls && !entry.networkSelect) {
        const label = element("label", result.networkType);
        const select = element("select");
        select.add(new Option("Unlinked", 0));
        for (let n = 1; n <= 12; n++) select.add(new Option("Network " + n, n));
        select.value = entry.network;
        select.onchange = () => { entry.network = Number(select.value); updateForce(); };
        label.append(select);
        entry.skillControls.append(label);
        entry.networkSelect = select;
      }
      entry.baseBV = entry.bv = result.bv;
      entry.bsp = result.bsp;
      entry.price.textContent = entry.supportAsset ? entry.bsp + " BSP | " + entry.bv + " BV" : "BV " + entry.bv;
    } catch (error) {
      if (revision !== entry.revision) return;
      entry.failed = true;
      entry.price.textContent = error.message;
    } finally {
      if (revision === entry.revision) {
        entry.loading = false;
        updateForce();
      }
    }
  }

  limit.addEventListener("input", updateForce);
  type.addEventListener("change", renderCatalog);
  search.addEventListener("input", renderCatalog);
  drop.addEventListener("dragover", event => {
    if (!event.dataTransfer.types.includes("application/x-megamek-unit")) return;
    event.preventDefault();
    event.dataTransfer.dropEffect = "copy";
    drop.classList.add("drag-over");
  });
  drop.addEventListener("dragleave", event => {
    if (!drop.contains(event.relatedTarget)) drop.classList.remove("drag-over");
  });
  drop.addEventListener("drop", event => {
    drop.classList.remove("drag-over");
    const id = event.dataTransfer.getData("application/x-megamek-unit");
    if (!id) return;
    event.preventDefault();
    const unit = catalog.units.find(candidate => candidate.id === Number(id));
    if (unit) addUnit(unit);
  });
  start.addEventListener("click", async () => {
    if (starting || start.disabled) return;
    starting = true;
    setup.inert = true;
    updateForce();
    status.textContent = hostedRoom ? "Submitting force..." : "Starting MegaMek...";
    try {
      if (hostedRoom) {
        const room = await request("/api/matches/ready", { units: roster.map(wireUnit), strikes: strikePlan.map(card => card.id) });
        starting = false;
        setup.inert = false;
        window.ttcLauncher.forceSubmitted(room);
      } else {
        const bot = botOrder();
        consent.checked = false;
        await request("/api/setup/start", {
          layout: maps.layout(), units: roster.map(wireUnit), bvLimit: limit.value === "" ? null : Number(limit.value),
          bot, opfor: opforOrder(), victoryRules: window.ttcLauncher.preferences.victoryRules, environment: window.ttcLauncher.preferences.environment, optionalRules: window.ttcLauncher.preferences.optionalRules, calledShots: window.ttcLauncher.preferences.calledShots, totalWarfare: window.ttcLauncher.preferences.totalWarfare,
          bspLimit: supportBsp.value === "" ? null : Number(supportBsp.value),
          strikes: strikePlan.map(card => card.id)
        });
      }
    } catch (error) {
      starting = false;
      setup.inert = false;
      updateForce();
      status.textContent = error.message;
    }
  });
})();
