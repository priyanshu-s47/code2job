C2J.$$("[data-say]").forEach(button => button.addEventListener("click", () => {
    C2J.$$("[data-say]").forEach(other => other.setAttribute("aria-pressed", other === button));
    C2J.$$("[data-text]").forEach(text => text.hidden = text.dataset.text !== button.dataset.say);
}));
