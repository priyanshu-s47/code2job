/* One program in five languages: choose, run, or take it to the tutor. */
(() => {
    const {$, $$, el, store, busy, copyButton, openInTutor} = C2J;
    const tabs = $$("[data-lang]");
    const files = {...$("#program").dataset};
    const output = $("#output");
    let lang = "python";

    const shown = () => $(`[data-code="${lang}"]`).textContent;
    function choose(next) {
        lang = next;
        tabs.forEach(tab => tab.setAttribute("aria-selected", tab.dataset.lang === lang));
        $$("[data-code]").forEach(block => block.hidden = block.dataset.code !== lang);
        output.hidden = true;
        $("#error").textContent = "";
    }
    tabs.forEach(tab => tab.addEventListener("click", () => { choose(tab.dataset.lang); store.set("program-language", lang); }));
    if (tabs.some(tab => tab.dataset.lang === store.get("program-language"))) choose(store.get("program-language"));

    $("#programActions").append(copyButton(shown, "Copy code"));
    $("#try").addEventListener("click", () => openInTutor(lang, shown()));
    $("#run").addEventListener("click", () => busy($("#run"), "Running", $("#error"), async () => {
        const say = text => { output.hidden = false; output.replaceChildren(el("p", {}, text)); };
        const result = await C2JRun.run(lang, shown(), "", files, say).catch(problem => { output.hidden = true; throw problem; });
        output.hidden = false;
        output.replaceChildren(...[result.output && el("pre", {}, result.output), result.error && el("pre", {class: "bad"}, result.error)].filter(Boolean));
    }));
})();
