const deviceForm = document.getElementById("device-form");
const deviceMode = document.getElementById("device-mode");

function markerIncludes(element, marker, value) {
    const values = (element.dataset[marker] || "").split(/\s+/).filter(Boolean);
    return values.length === 0 || values.includes(value);
}

function updateDeviceFields(keepSubmittedMode = false) {
    const form = deviceForm.value;
    for (const option of deviceMode.options) {
        // Keep a rejected pair visible until the administrator changes a selection.
        const applicable = (keepSubmittedMode && option.selected) || markerIncludes(option, "applicableForms", form);
        option.hidden = !applicable;
        option.disabled = !applicable;
    }
    if (deviceMode.selectedOptions[0]?.disabled) {
        const replacement = Array.from(deviceMode.options).find(option => !option.disabled);
        if (replacement) {
            deviceMode.value = replacement.value;
        }
    }

    const mode = deviceMode.value;
    for (const wrapper of document.querySelectorAll("[data-applicable-forms]")) {
        if (wrapper.tagName === "OPTION") {
            continue;
        }
        const applicable = markerIncludes(wrapper, "applicableForms", form)
            && markerIncludes(wrapper, "applicableModes", mode);
        wrapper.hidden = !applicable;
        wrapper.querySelectorAll("input, select, textarea").forEach(control => control.disabled = !applicable);
    }
}

deviceForm?.addEventListener("change", () => updateDeviceFields());
deviceMode?.addEventListener("change", () => updateDeviceFields());
if (deviceForm && deviceMode) {
    updateDeviceFields(Boolean(document.querySelector("[data-error-summary]")));
}
