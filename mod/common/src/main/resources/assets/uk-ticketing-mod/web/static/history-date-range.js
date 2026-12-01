const historyPeriod = document.getElementById("history-period");
const customRange = document.getElementById("history-custom-range");

function synchroniseHistoryDateRange() {
    if (!historyPeriod || !customRange) return;
    const custom = historyPeriod.value === "custom";
    customRange.hidden = !custom;
    customRange.disabled = !custom;
}

historyPeriod?.addEventListener("change", synchroniseHistoryDateRange);
synchroniseHistoryDateRange();
