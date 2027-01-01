/* Shared helpers. Everything from the AI is added as text, never as HTML. */
const C2J = (() => {

    const $ = (selector, root = document) => root.querySelector(selector);
    const $$ = (selector, root = document) => [...root.querySelectorAll(selector)];

    /** el("p", {class: "x", onclick: fn}, "text", childNode) */
    function el(tag, props = {}, ...children) {
        const node = document.createElement(tag);
        for (const [key, value] of Object.entries(props)) {
            if (value === false || value == null) continue;
            if (key in node && key !== "list") node[key] = value;
            else node.setAttribute(key === "class" ? "class" : key, value === true ? "" : value);
        }
        node.append(...children.flat(Infinity).filter(child => child != null && child !== false && child !== ""));
        return node;
    }

    const list = (items, className) => el("ul", {class: className}, (items || []).map(item => el("li", {}, item)));

    async function request(url, body) {
        const isFile = body instanceof FormData;
        let response;
        try {
            response = await fetch(url, {
                method: "POST",
                headers: isFile ? {} : {"Content-Type": "application/json"},
                body: isFile ? body : JSON.stringify(body)
            });
        } catch {
            throw new Error("No connection. Check your internet and try again.");
        }
        if (!response.ok) {
            const problem = await response.json().catch(() => ({}));
            throw new Error(problem.message || "That did not work. Try again in a moment.");
        }
        return response;
    }

    const post = async (url, body) => (await request(url, body)).json();

    /* The same question on the same page gets the same answer, without asking the AI again. */
    const answers = new Map();
    async function postOnce(url, body) {
        const key = url + JSON.stringify(body);
        if (!answers.has(key)) answers.set(key, await post(url, body));
        return answers.get(key);
    }

    /** Runs a task with the button showing progress, and shows any problem next to it. */
    async function busy(button, label, errorBox, task) {
        if (button.getAttribute("aria-busy") === "true") return;
        const before = [...button.childNodes];
        errorBox.textContent = "";
        button.setAttribute("aria-busy", "true");
        button.replaceChildren(label);
        try {
            await task();
        } catch (problem) {
            errorBox.textContent = problem.message;
        } finally {
            button.removeAttribute("aria-busy");
            button.replaceChildren(...before);
        }
    }

    function copyButton(getText, label = "Copy") {
        const button = el("button", {class: "button quiet small", type: "button"}, label);
        button.addEventListener("click", async () => {
            try {
                await navigator.clipboard.writeText(getText());
                button.textContent = "Copied";
            } catch {
                button.textContent = "Select the text and copy it";
            }
            setTimeout(() => button.textContent = label, 2000);
        });
        return button;
    }

    /* Drafts live in this browser only. Storage can be full or blocked, and the tools must still work. */
    const store = {
        get(key) {
            try { return JSON.parse(localStorage.getItem("c2j-" + key)); } catch { return null; }
        },
        set(key, value) {
            try { localStorage.setItem("c2j-" + key, JSON.stringify(value)); } catch { /* the draft is just not saved */ }
        },
        clear() {
            try { Object.keys(localStorage).filter(key => key.startsWith("c2j-")).forEach(key => localStorage.removeItem(key)); } catch { /* nothing to clear */ }
        }
    };

    /** Saves form fields as they change and puts them back on the next visit. */
    function remember(form, key) {
        const saved = store.get(key) || {};
        for (const [name, value] of Object.entries(saved)) {
            const field = form.elements[name];
            if (field && value !== "") field.value = value;
        }
        form.addEventListener("input", () => {
            const values = Object.fromEntries(new FormData(form));
            for (const name of Object.keys(values)) if (typeof values[name] !== "string") delete values[name];
            store.set(key, values);
        });
    }

    /** The saved resume as plain text, for the other tools. */
    function resumeText() {
        const r = store.get("resume")?.resume;
        if (!r || !r.fullName) return "";
        const entries = (title, items) => items?.length
            ? [title, ...items.flatMap(e => [[e.title, e.place, e.dates, e.link].filter(Boolean).join(", "), ...(e.bullets || []).map(b => "- " + b)])] : [];
        return [r.fullName, r.headline, [r.email, r.phone, r.location, ...(r.links || [])].filter(Boolean).join(", "),
            ...(r.summary ? ["Summary", r.summary] : []),
            ...(r.skills?.length ? ["Skills", ...r.skills.map(s => `${s.name}: ${s.items}`)] : []),
            ...entries("Experience", r.experience), ...entries("Projects", r.projects), ...entries("Education", r.education),
            ...(r.extras?.length ? ["Additional Information", ...r.extras.map(x => "- " + x)] : [])
        ].filter(Boolean).join("\n");
    }

    function fill(textarea, text) {
        textarea.value = text.slice(0, 20000);
        textarea.dispatchEvent(new Event("input", {bubbles: true}));
    }

    const menu = $(".menu-button");
    menu?.addEventListener("click", () => {
        const open = $("#menu").classList.toggle("open");
        menu.setAttribute("aria-expanded", open);
    });

    const groups = $$(".menu-group");
    groups.forEach(group => $("button", group).addEventListener("click", () => {
        const opening = !group.classList.contains("open");
        groups.forEach(other => toggleGroup(other, other === group && opening));
    }));
    function toggleGroup(group, open) {
        group.classList.toggle("open", open);
        $("button", group).setAttribute("aria-expanded", open);
    }
    document.addEventListener("click", event => { if (!event.target.closest(".menu-group")) groups.forEach(group => toggleGroup(group, false)); });
    document.addEventListener("keydown", event => {
        if (event.key !== "Escape") return;
        const open = groups.find(group => group.classList.contains("open"));
        if (open) { toggleGroup(open, false); $("button", open).focus(); }
    });

    // Fonts arrive after the page is readable.
    $$("link[data-fonts]").forEach(link => link.media = "all");

    $("[data-clear-drafts]")?.addEventListener("click", event => {
        if (!confirm("Delete your resume, plan, lessons and drafts from this browser? This cannot be undone.")) return;
        store.clear();
        event.target.replaceWith("Deleted. Reload the page to start fresh.");
    });

    $$("[data-read-into]").forEach(input => input.addEventListener("change", () => {
        if (!input.files.length) return;
        const form = input.closest("form");
        busy(input.parentElement, "Reading file", $(".error", form), async () => {
            const body = new FormData();
            body.append("file", input.files[0]);
            const {text} = await post("/api/resume/read-file", body);
            fill(document.getElementById(input.dataset.readInto), text);
        }).finally(() => input.value = "");
    }));

    $$("[data-use-resume]").forEach(button => {
        button.hidden = !resumeText();
        button.addEventListener("click", () => fill(document.getElementById(button.dataset.useResume), resumeText()));
    });

    return {$, $$, el, list, request, post, postOnce, busy, copyButton, store, remember, resumeText};
})();
