/* A ready letter: the blanks fill the text in this browser. Once you edit the text by hand, it is yours and stays as it is. */
(() => {
    const {$, el, store, copyButton} = C2J;
    const form = $("#letter");
    const subject = $("#subject");
    const body = $("#body");
    const fields = [...form.querySelectorAll(".panel input")];
    const key = "letter-" + form.dataset.slug;
    const shared = store.get("letter-me") || {};
    const saved = store.get(key) || {};
    const edited = new Set();

    fields.forEach(field => field.value = saved[field.name] ?? (field.name === "name" ? shared.name : "") ?? "");

    function fill(text) {
        const value = id => form.elements[id].value.trim();
        return text.split("\n").map(line => {
            const optional = /^\?(\w+)\|(.*)$/.exec(line);
            return optional ? (value(optional[1]) ? optional[2] : null) : line;
        }).filter(line => line !== null).join("\n")
            .replace(/\{(\w+)\}/g, (_, id) => value(id) || `[${form.elements[id].labels[0].textContent}]`)
            .replace(/\n{3,}/g, "\n\n").replace(/\.\.(?=\s|$)/g, ".");
    }

    function draw() {
        for (const box of [subject, body]) if (!edited.has(box)) box.value = fill(box.dataset.text);
        $("#mail").href = `mailto:?subject=${encodeURIComponent(subject.value)}&body=${encodeURIComponent(body.value.replace(/\n/g, "\r\n"))}`;
    }

    fields.forEach(field => field.addEventListener("input", () => {
        store.set(key, Object.fromEntries(fields.map(f => [f.name, f.value])));
        if (field.name === "name") store.set("letter-me", {name: field.value});
        draw();
    }));
    [subject, body].forEach(box => box.addEventListener("input", () => { edited.add(box); draw(); }));
    form.addEventListener("submit", event => event.preventDefault());

    $("#copy").replaceWith(Object.assign(copyButton(() => body.value, "Copy the letter"), {className: "button"}));
    $("#word").addEventListener("click", () => {
        // Word opens HTML. The text goes in as text, so nothing a visitor types can become markup.
        const page = el("div", {}, body.value.split(/\n{2,}/).map(part => el("p", {style: "margin:0 0 12pt"}, part.split("\n").flatMap((line, i) => i ? [el("br"), line] : [line]))));
        const file = new Blob([`\ufeff<html><head><meta charset="utf-8"></head><body style="font:12pt Calibri,sans-serif">${page.innerHTML}</body></html>`], {type: "application/msword"});
        const save = el("a", {href: URL.createObjectURL(file), download: form.dataset.slug + ".doc"});
        save.click();
        setTimeout(() => URL.revokeObjectURL(save.href), 1000);
    });
    draw();
})();
