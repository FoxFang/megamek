// Lobby presentation only. Catalog IDs remain local to the current server session.
window.ttcLobby = (() => {
  const narrow = matchMedia("(max-width: 940px)");
  const tabs = document.querySelector("#lobby-tabs");
  const mode = document.querySelector("#art-mode");
  const panels = [...document.querySelectorAll(".setup-columns > section")];
  const scene = document.querySelector("#catalog-details");
  const sprites = new Map();
  const art = [
    { chassis: "shadow-fox", file: "shadow-fox.webp", position: "50% 40%" },
    { chassis: "red-hunter", file: "red-hunter.webp", position: "50% 44%" },
    { chassis: "rabid-fox", file: "rabid-fox.webp", position: "50% 42%" },
    { chassis: "balgaire", file: "Balgaire.png", position: "2% 35%", zoom: 1.55 }
  ];

  function view(id, focus = true) {
    for (const panel of panels) panel.classList.toggle("current-view", panel.id === id);
    for (const button of tabs.children) button.setAttribute("aria-pressed", String(button.getAttribute("aria-controls") === id));
    if (focus && narrow.matches) {
      const heading = document.querySelector("#" + id + " h2");
      heading.tabIndex = -1;
      heading.focus({ preventScroll: true });
      tabs.scrollIntoView({ block: "start" });
    }
  }
  for (const button of tabs.children) button.addEventListener("click", () => view(button.getAttribute("aria-controls")));

  function sprite(unit) {
    const image = new Image();
    image.alt = "";
    image.draggable = false;
    image.loading = "lazy";
    image.addEventListener("error", () => image.classList.add("unavailable"));
    image.src = sprites.get(unit.id) ?? "/catalog-sprite/" + unit.id;
    return image;
  }

  // The gateway's exact tileset mapping is the chassis identity. Compare the
  // decoded sprites, never unit labels, aliases or installation-specific IDs.
  function pixels(image) {
    const canvas = document.createElement("canvas");
    canvas.width = image.naturalWidth;
    canvas.height = image.naturalHeight;
    const ctx = canvas.getContext("2d");
    ctx.drawImage(image, 0, 0);
    return ctx.getImageData(0, 0, canvas.width, canvas.height).data;
  }
  let references;
  async function chassisOf(image) {
    await image.decode();
    references ??= Promise.all(art.map(async entry => {
      const ref = new Image();
      ref.src = "/assets/lobby/" + entry.chassis + ".png";
      await ref.decode();
      return { key: entry.chassis, width: ref.naturalWidth, height: ref.naturalHeight, data: pixels(ref) };
    }));
    const data = pixels(image);
    const matches = (await references).filter(ref => ref.width === image.naturalWidth && ref.height === image.naturalHeight
      && data.every((byte, i) => byte === ref.data[i]));
    return matches.length === 1 ? matches[0].key : null;
  }
  function matchArt(unit) {
    for (const key of ["variant", "chassis"]) {
      if (!unit[key]) continue;
      const found = art.filter(row => row[key] === unit[key]);
      if (found.length) return found.length === 1 ? found[0] : null;
    }
    return null;
  }

  const autoArt = () => mode.getAttribute("aria-pressed") === "true";
  let revision = 0;
  async function paint() {
    const token = ++revision;
    const host = scene.querySelector(".scope");
    if (!host?.querySelector(".sprite")) return;
    host.querySelector(".illustration")?.remove();
    if (!autoArt()) return;
    try {
      const chassis = await chassisOf(host.querySelector(".sprite"));
      const entry = matchArt({ chassis, variant: host.dataset.variant });
      if (!entry || token !== revision || !host.isConnected) return;
      const image = new Image();
      image.alt = "";
      image.draggable = false;
      image.className = "illustration";
      image.style.objectPosition = entry.position;
      if (entry.zoom) {
        image.style.transformOrigin = entry.position;
        image.style.transform = "scale(" + entry.zoom + ")";
      }
      image.src = entry.file === "Balgaire.png" ? "/assets/inari/" + entry.file : "/assets/lobby/" + entry.file;
      await image.decode();
      if (token === revision && host.isConnected) host.append(image);
    } catch {
      // Keep the tactical sprite if optional artwork cannot be identified or decoded.
    }
  }
  function setArt(enabled) {
    mode.setAttribute("aria-pressed", String(enabled));
    mode.textContent = enabled ? "Auto art" : "Sprites";
    paint();
  }
  mode.addEventListener("click", () => setArt(!autoArt()));

  function hero(unit, item) {
    sprites.set(unit.id, item.sprite);
    const block = document.createElement("div");
    block.className = "hero";
    const scope = document.createElement("div");
    scope.className = "scope";
    if (unit.variantId) scope.dataset.variant = unit.variantId;
    const image = sprite(unit);
    image.loading = "eager";
    image.className = "sprite";
    image.alt = item.name + " sprite";
    scope.append(image);
    const caption = document.createElement("div");
    caption.className = "caption";
    const kind = document.createElement("small");
    kind.textContent = [unit.techBase, unit.type, unit.year || null].filter(Boolean).join(" / ");
    const name = document.createElement("h3");
    name.textContent = item.name;
    caption.append(kind, name);
    block.append(scope, caption);
    return block;
  }
  return { view, sprite, paint, hero, autoArt, setArt };
})();
