export function installGestureDebug(viewport, gestureState) {
  const events = [];
  const activePointers = new Set();
  const types = [
    "pointerdown", "pointermove", "pointerup", "pointercancel", "gotpointercapture",
    "lostpointercapture", "touchstart", "touchmove", "touchend", "touchcancel", "wheel", "click"
  ];
  const describe = node => node instanceof Element ? {
    tag: node.localName, id: node.id, classes: [...node.classList],
    hex: node.closest(".hex")?.getAttribute("aria-label")
  } : null;
  const point = ({ clientX: x, clientY: y }) => ({ x, y });
  const viewportState = () => ({
    left: viewport.scrollLeft, top: viewport.scrollTop,
    width: viewport.clientWidth, height: viewport.clientHeight,
    scrollWidth: viewport.scrollWidth, scrollHeight: viewport.scrollHeight,
    ...gestureState()
  });

  for (const type of types) {
    window.addEventListener(type, event => {
      const path = event.composedPath();
      const coords = point(event.changedTouches?.[0] ?? event);
      const bounds = viewport.getBoundingClientRect();
      const overMap = coords.x >= bounds.left && coords.x < bounds.right
        && coords.y >= bounds.top && coords.y < bounds.bottom;
      if (!path.includes(viewport) && !path.includes(viewport.parentElement) && !overMap
          && !activePointers.has(event.pointerId)) return;
      if (type === "pointerdown") activePointers.add(event.pointerId);
      if (type === "pointerup" || type === "pointercancel") activePointers.delete(event.pointerId);
      const row = {
        type, time: Math.round(event.timeStamp), trusted: event.isTrusted,
        target: describe(event.target), hit: describe(document.elementFromPoint(coords.x ?? -1, coords.y ?? -1)),
        ...point(event), pointerId: event.pointerId, pointerType: event.pointerType,
        isPrimary: event.isPrimary, button: event.button, buttons: event.buttons,
        cancelable: event.cancelable, touchCount: event.touches?.length,
        touches: event.changedTouches && Array.from(event.changedTouches,
          touch => ({ id: touch.identifier, target: describe(touch.target), ...point(touch) })),
        before: viewportState()
      };
      if (type === "wheel") {
        const deltaMode = event.deltaMode;
        Object.assign(row, { deltaMode, deltaX: event.deltaX, deltaY: event.deltaY, ctrlKey: event.ctrlKey });
      }
      if (type === "pointerdown" || type === "touchstart") {
        row.gesturePath = path.filter(node => node instanceof Element).map(node => {
          const style = getComputedStyle(node);
          return { ...describe(node), touchAction: style.touchAction, pointerEvents: style.pointerEvents,
            overflowX: style.overflowX, overflowY: style.overflowY };
        });
      }
      events.push(row);
      if (events.length > 500) events.shift();
      setTimeout(() => {
        row.defaultPrevented = event.defaultPrevented;
        row.after = viewportState();
      }, 0);
    }, { capture: true, passive: true });
  }

  window.ttcGestureDebug = {
    clear: () => { events.length = 0; },
    report: () => JSON.stringify({
      browser: navigator.userAgent,
      maxTouchPoints: navigator.maxTouchPoints,
      touchAction: getComputedStyle(viewport).touchAction,
      viewport: viewportState(),
      events
    }, null, 2)
  };
}
