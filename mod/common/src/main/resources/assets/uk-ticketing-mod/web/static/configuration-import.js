function hideEmbeddedPreview(editor) {
    editor.querySelector("[data-configuration-import-result]").hidden = true;
}

hideEmbeddedPreview(document.querySelector("main[data-configuration-import-edit]"));

document.addEventListener("submit", async (event) => {
    const form = event.target;
    const editor = form.closest("main[data-configuration-import-edit]");
    if (!editor) {
        return;
    }

    event.preventDefault();
    const button = form.querySelector('button[value="preview"]');
    if (button.disabled) {
        return;
    }
    const documentInput = form.elements.namedItem("bundleJson");
    const status = editor.querySelector('[role="status"]');
    const body = new URLSearchParams(new FormData(form));
    body.set("action", "preview");
    body.delete("previewResponse");
    button.disabled = true;
    documentInput.readOnly = true;

    try {
        const response = await fetch(form.getAttribute("action"), {
            method: "POST",
            body,
            mode: "same-origin",
            redirect: "error"
        });
        const result = new DOMParser().parseFromString(await response.text(), "text/html");
        if (response.status === 400) {
            const rejected = result.querySelector("main[data-configuration-import-edit]");
            const returnedInput = rejected?.querySelector('textarea[name="bundleJson"]');
            if (returnedInput) {
                // Unparseable input must stay in the open page, outside the server response.
                if (returnedInput.value === "" && documentInput.value !== "") {
                    returnedInput.value = documentInput.value;
                }
                hideEmbeddedPreview(rejected);
                editor.replaceWith(rejected);
                rejected.querySelector("[data-error-summary]")?.focus();
                return;
            }
        }
        if (response.ok) {
            const confirm = result.querySelector("main[data-configuration-import-confirm]");
            if (confirm) {
                editor.replaceWith(confirm);
                document.title = result.title;
                const heading = confirm.querySelector("h1");
                heading.tabIndex = -1;
                heading.focus();
                return;
            }
        }
        status.textContent = "Preview could not be completed. Check that you are signed in, then try again.";
    } catch {
        status.textContent = "Preview could not be completed. Check your connection and sign-in, then try again.";
    } finally {
        documentInput.readOnly = false;
        button.disabled = false;
    }
});
