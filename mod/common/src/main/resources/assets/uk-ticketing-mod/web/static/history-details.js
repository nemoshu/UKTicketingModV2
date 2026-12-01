function controlledDetailRows(button) {
    return button.getAttribute("aria-controls")
        .split(/\s+/)
        .filter(id => id.length > 0)
        .map(id => document.getElementById(id))
        .filter(row => row !== null);
}

function setJourneyOpen(button, open) {
    controlledDetailRows(button).forEach(row => row.hidden = !open);
    button.setAttribute("aria-expanded", String(open));
}

function synchroniseShowAll() {
    const toggles = document.querySelectorAll(".history-toggle-all");
    const controls = Array.from(document.querySelectorAll(".history-summary-control"));
    const allOpen = controls.length > 0 && controls.every(button => button.getAttribute("aria-expanded") === "true");
    toggles.forEach(button => {
        button.setAttribute("aria-expanded", String(allOpen));
        button.textContent = allOpen ? "Hide all charging detail" : "Show all charging detail";
    });
}

document.querySelectorAll(".history-frame").forEach(row => {
    const button = row.querySelector(".history-summary-control");
    if (!button) return;

    button.addEventListener("click", () => {
        const open = button.getAttribute("aria-expanded") !== "true";
        setJourneyOpen(button, open);
        synchroniseShowAll();
    });

    row.addEventListener("click", event => {
        if (!button.contains(event.target)) {
            button.click();
        }
    });
});

document.querySelectorAll(".history-toggle-all").forEach(button => button.addEventListener("click", function () {
    const open = this.getAttribute("aria-expanded") !== "true";
    document.querySelectorAll(".history-summary-control").forEach(button => setJourneyOpen(button, open));
    synchroniseShowAll();
}));
