(() => {
    const wrapper = document.querySelector("[data-discount-input]");
    if (!wrapper) return;

    const modes = Array.from(wrapper.querySelectorAll('input[name="discountMode"]'));
    const catalogue = wrapper.querySelector('[name="discountSelection"]');
    const newId = wrapper.querySelector('[name="newDiscountId"]');

    const applyMode = () => {
        const mode = modes.find((control) => control.checked)?.value || "catalogue";
        catalogue.disabled = mode !== "catalogue";
        newId.disabled = mode !== "new";
    };

    modes.forEach((control) => control.addEventListener("change", applyMode));
    applyMode();
})();
