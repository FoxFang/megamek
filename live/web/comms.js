(() => {
  const dialog = document.querySelector("#comms-dialog");
  const launchers = [...document.querySelectorAll("[data-comms]")];
  const channels = [...dialog.querySelectorAll("[data-channel]")];
  const log = dialog.querySelector("#comms-log");
  const form = dialog.querySelector("#comms-form");
  const input = dialog.querySelector("#comms-text");
  const recipient = dialog.querySelector("#comms-recipient");
  const recipientField = dialog.querySelector("#comms-recipient-field");
  const status = dialog.querySelector("#comms-status");
  let view;
  let channel;
  let cursor = 0;
  let unread = 0;
  let pending = false;
  let opener;

  function renderLaunchers() {
    for (const button of launchers) {
      button.hidden = !view;
      const label = unread ? "Comms (" + unread + ")" : "Comms";
      if (button.id === "game-chat") {
        button.title = label;
        button.setAttribute("aria-label", label);
        button.classList.toggle("unread", unread > 0);
      } else button.textContent = label;
    }
  }

  function recipients() {
    if (channel === "INDIVIDUAL") {
      return view.players.filter(player => player.id !== view.self).map(player => [player.id, player.name]);
    }
    if (channel === "ENEMY") {
      return [...new Set(view.players.filter(player => player.team !== view.team).map(player => player.team))]
        .map(team => [team, "Team " + team]);
    }
    return [];
  }

  function renderComposer() {
    for (const button of channels) {
      const choice = button.dataset.channel;
      button.hidden = choice === "SERVER" ? !view.server : view.self == null;
      button.disabled = (choice === "INDIVIDUAL" || choice === "ENEMY") &&
        !view.players.some(player => choice === "ENEMY" ? player.team !== view.team : player.id !== view.self);
      button.setAttribute("aria-pressed", String(choice === channel));
    }
    const options = recipients();
    const previous = recipient.value;
    recipientField.hidden = channel !== "INDIVIDUAL" && channel !== "ENEMY";
    recipient.replaceChildren(...options.map(([id, name]) => new Option(name, id)));
    if (options.some(([id]) => String(id) === previous)) recipient.value = previous;
    input.placeholder = channel === "SERVER" ? "Message or MegaMek slash command" : "Message";
    form.querySelector("button[type=submit]").disabled = pending ||
      (!recipientField.hidden && !options.length) || (channel === "SERVER" && !view.server);
  }

  function update(next) {
    if (next?.session !== view?.session) {
      if (dialog.open) dialog.close();
      log.replaceChildren();
      input.value = "";
      status.textContent = "";
      cursor = unread = 0;
      pending = false;
      channel = next?.self == null ? "SERVER" : "TEAM";
    }
    const prior = view;
    view = next;
    if (view) {
      const follow = log.scrollHeight - log.clientHeight - log.scrollTop < 12;
      for (const message of view.messages) {
        if (message.sequence <= cursor) continue;
        const row = document.createElement("p");
        const label = document.createElement("strong");
        label.textContent = message.channel === "SERVER" ? "[Server] "
          : "[" + (message.channel === "INDIVIDUAL" ? "Direct to " : message.channel === "ENEMY" ? "To " : "") + message.destination + "] " + message.sender + ": ";
        row.append(label, document.createTextNode(message.text));
        log.append(row);
        if (log.childElementCount > 100) log.firstElementChild.remove();
        cursor = message.sequence;
        if (!dialog.open) unread = Math.min(100, unread + 1);
      }
      if (follow) log.scrollTop = log.scrollHeight;
      const configuration = ({ self, team, server, players }) => JSON.stringify([self, team, server, players]);
      if (!prior || configuration(prior) !== configuration(view)) renderComposer();
    }
    renderLaunchers();
  }

  for (const button of launchers) button.addEventListener("click", () => {
    if (!view) return;
    opener = button;
    unread = 0;
    renderLaunchers();
    renderComposer();
    dialog.showModal();
    log.scrollTop = log.scrollHeight;
    input.focus();
  });
  dialog.addEventListener("close", () => opener?.focus());
  for (const button of channels) button.addEventListener("click", () => {
    channel = button.dataset.channel;
    status.textContent = "";
    renderComposer();
    (recipientField.hidden ? input : recipient).focus();
  });

  form.addEventListener("submit", async event => {
    event.preventDefault();
    if (!view || pending) return;
    const original = input.value.trim();
    const server = /^\/server(?:\s|$)/i.test(original);
    const text = server ? original.slice(7).trim() : original;
    if (!text || text.length > 500) {
      status.textContent = "Enter a message of up to 500 characters. Use /server followed by a message or command.";
      return;
    }
    const session = view.session;
    const order = { session, channel: server ? "SERVER" : channel, text };
    if (!server && !recipientField.hidden) order.recipient = Number(recipient.value);
    pending = true;
    renderComposer();
    status.textContent = "";
    try {
      const response = await fetch("/api/comms", {
        method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(order)
      });
      const reply = await response.json();
      if (!response.ok) throw new Error(reply.error);
      if (view?.session === session && input.value.trim() === original) input.value = "";
    } catch (error) {
      if (view?.session === session) status.textContent = error.message || "Could not send the message.";
    } finally {
      if (view?.session === session) {
        pending = false;
        renderComposer();
        if (dialog.open) input.focus();
      }
    }
  });

  window.ttcComms = {
    query: () => view ? "?comms=" + view.session + ":" + cursor : "",
    update
  };
})();
