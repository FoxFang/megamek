(() => {
  const title = document.querySelector("#match-result-title");
  const winners = document.querySelector("#match-winners");
  const units = document.querySelector("#match-final-units");
  const report = document.querySelector("#match-final-report");
  const returnButton = document.querySelector("#match-result-return");
  const resultError = document.querySelector("#match-result-error");
  const surrenderButtons = document.querySelectorAll("#surrender-hud, #surrender-report");
  const modal = document.querySelector("#surrender-dialog");
  const confirm = document.querySelector("#surrender-confirm");
  const surrenderError = document.querySelector("#surrender-error");
  let latest;
  let rendered;

  function openSurrender() {
    if (!latest?.canSurrender || latest.surrenderPending) return;
    surrenderError.textContent = "";
    modal.showModal();
  }

  for (const button of surrenderButtons) button.addEventListener("click", openSurrender);

  confirm.addEventListener("click", async () => {
    if (confirm.disabled || !latest?.canSurrender || latest.surrenderPending) return;
    confirm.disabled = true;
    try {
      const response = await fetch("/api/surrender", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify({ gameId: latest.gameId })
      });
      const value = await response.json();
      if (!response.ok) throw new Error(value.error ?? "Unable to forfeit this match.");
      for (const button of surrenderButtons) button.disabled = true;
      modal.close();
    } catch (error) {
      surrenderError.textContent = error.message;
    } finally {
      confirm.disabled = false;
    }
  });

  window.ttcVictory = {
    updateSurrender(state) {
      latest = state;
      for (const button of surrenderButtons) {
        button.hidden = !state.canSurrender;
        button.disabled = Boolean(state.surrenderPending);
      }
      if (modal.open && (!state.canSurrender || state.surrenderPending)) modal.close();
    },
    render(state) {
      const outcome = state?.victory;
      if (!outcome) return;
      const key = JSON.stringify([state.gameId, outcome]);
      if (key === rendered) return;
      rendered = key;
      title.dataset.outcome = outcome.result;
      title.textContent = { victory: "Victory", defeat: "Defeat", draw: "Draw" }[outcome.result] ?? "Match result";
      winners.textContent = outcome.winners.length ? "Winner: " + outcome.winners.join(", ") : "";
      units.replaceChildren(...outcome.units.map(unit => {
        const row = document.createElement("li");
        const name = document.createElement("strong");
        const player = document.createElement("span");
        const status = document.createElement("b");
        name.textContent = unit.name;
        player.textContent = unit.player;
        status.textContent = unit.status;
        status.dataset.status = unit.status;
        row.append(name, player, status);
        return row;
      }));
      units.hidden = !outcome.units.length;
      report.open = false;
      report.hidden = !outcome.report;
      report.querySelector("p").textContent = outcome.report;
      returnButton.textContent = state.room || state.remoteAddress ? "Return to lobby" : "Main menu";
      resultError.textContent = "";
    },
    onReturn(action) {
      returnButton.addEventListener("click", async () => {
        if (returnButton.disabled) return;
        returnButton.disabled = true;
        resultError.textContent = "";
        try {
          await action();
        } catch (error) {
          resultError.textContent = error.message;
        } finally {
          returnButton.disabled = false;
        }
      });
    }
  };
})();
