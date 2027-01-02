/* Shared helpers. Everything from the AI is added as text, never as HTML. */
const C2J = (() => {

    /* ---------- language ---------- */

    const PREFIX = document.documentElement.dataset.prefix || "";
    const WORDS = window.C2J_WORDS || {};
    const literal = text => text.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
    // "Hint: {0}" also fits "Hint: use a loop". What stands at {0} is translated too, when we know it.
    const PATTERNS = Object.entries(WORDS).filter(([english]) => english.includes("{0}"))
        .map(([english, said]) => [new RegExp("^" + english.split(/\{\d\}/).map(literal).join("([\\s\\S]+?)") + "$"), said]);

    function t(text) {
        const english = text.trim();
        if (!english || !PREFIX) return text;
        if (WORDS[english]) return text.replace(english, () => WORDS[english]);
        for (const [pattern, said] of PATTERNS) {
            const m = pattern.exec(english);
            if (m) return said.replace(/\{(\d)\}/g, (_, i) => t(m[Number(i) + 1]));
        }
        return text;
    }

    const link = path => PREFIX + path;
    // For dates and the microphone. A browser knows Tamil and English, but not Tamil in English letters.
    const locale = document.documentElement.lang.endsWith("-Latn") ? "en-IN" : document.documentElement.lang;

    /* Scripts write English. This puts it into the visitor's language before it is painted, and leaves code and people's own text alone. */
    const OWN = "pre, code, textarea, output, .sheet-page, .bubble.me, [translate=no]";
    function translateNode(node) {
        if (node.nodeType === Node.TEXT_NODE) {
            const own = node.parentElement?.closest(OWN + ", [translate=yes]");
            if (own && own.getAttribute("translate") !== "yes") return;
            const said = t(node.data);
            if (said !== node.data) node.data = said;
        } else if (node.nodeType === Node.ELEMENT_NODE) {
            for (const name of ["placeholder", "aria-label", "title"]) if (node.hasAttribute(name)) {
                const said = t(node.getAttribute(name));
                if (said !== node.getAttribute(name)) node.setAttribute(name, said);
            }
            if (node.matches("a[href^='/']") && !node.hreflang && !node.getAttribute("href").startsWith(PREFIX + "/")) node.setAttribute("href", link(node.getAttribute("href")));
            if (!node.matches(OWN)) node.childNodes.forEach(translateNode);
        }
    }
    if (PREFIX) new MutationObserver(changes => changes.forEach(change =>
        change.type === "childList" ? change.addedNodes.forEach(translateNode) : translateNode(change.target)))
        .observe(document.body, {childList: true, subtree: true, characterData: true, attributes: true, attributeFilter: ["placeholder"]});

    /* ---------- small helpers ---------- */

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

    /** Our own text, with `this` shown as code. */
    const rich = text => t(text || "").split(/`([^`]+)`/).map((part, i) => i % 2 ? el("code", {}, part) : part);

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

    /** An answer we already wrote, or null. Costs no AI. */
    async function known(question, topic = "") {
        try {
            const response = await fetch("/api/known?" + new URLSearchParams({q: question.slice(0, 200), topic, lang: PREFIX.slice(1) || "en"}));
            return response.status === 200 ? await response.json() : null;
        } catch { return null; }
    }

    /** Up to three of our answers that are close to the question. */
    async function near(question, topic = "") {
        try {
            const response = await fetch("/api/known/near?" + new URLSearchParams({q: question.slice(0, 200), topic, lang: PREFIX.slice(1) || "en"}));
            return response.ok ? await response.json() : [];
        } catch { return []; }
    }

    /** False when this site runs without any AI key. Then nothing offers to ask it. */
    const ai = document.querySelector("meta[name=ai]")?.content === "true";

    /** Hands a program to the tutor's free practice. It stays in this browser tab. */
    function openInTutor(lang, code, input = "") {
        try { sessionStorage.setItem("c2j-code", JSON.stringify({lang, code, input})); } catch { /* the tutor just opens empty */ }
        location.href = link("/tutor#" + lang);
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

    /* ---------- search: one small list, searched in the browser ---------- */

    const search = $("#search");
    const box = $("#searchText");
    const found = $("#found");
    let everything = null;
    const plain = text => text.toLowerCase().normalize("NFKC");

    async function openSearch() {
        search.showModal();
        box.select();
        everything ||= fetch(link("/search.json")).then(r => r.json()).then(list => list.map(([title, path, kind, words]) =>
            ({title, path, kind, name: plain(title), all: plain(title + " " + kind + " " + words)}))).catch(() => { everything = null; return []; });
        showFound();
    }

    async function showFound() {
        const list = await everything || [];
        const asked = plain(box.value).split(/[^\p{L}\p{M}\p{N}+#]+/u).filter(Boolean);
        const score = e => asked.reduce((sum, word) => sum + (e.name.split(" ").includes(word) ? 5 : e.name.includes(word) ? 3 : e.all.includes(word) ? 1 : -4), e.path.includes("#") ? -1 : 0);
        const hits = asked.length ? list.map(e => [score(e), e]).filter(([n]) => n > 0).sort((a, b) => b[0] - a[0]).slice(0, 12).map(([, e]) => e)
            : list.filter(e => ["/resume", "/calculators/in-hand-salary", "/questions/hr", "/letters/resignation-letter", "/programs/prime-number", "/learn/python"].includes(e.path));
        found.replaceChildren(...hits.map(e => el("li", {}, el("a", {href: link(e.path), onclick: () => search.close()}, el("strong", {}, e.title), el("span", {}, e.kind)))),
            asked.length ? el("li", {}, el("a", {href: "/mentor", onclick: event => { event.preventDefault(); search.close(); ask(box.value.trim()); }},
                el("strong", {}, "Ask the mentor this question"))) : "");
    }

    if (search) {
        $("[data-search]").addEventListener("click", openSearch);
        box.addEventListener("input", showFound);
        box.addEventListener("keydown", event => { if (event.key === "Enter") { event.preventDefault(); $("a", found)?.click(); } });
        search.addEventListener("click", event => { if (event.target === search) search.close(); });
        document.addEventListener("keydown", event => {
            if (event.key === "/" && !event.target.closest("input, textarea, select, [contenteditable]")) { event.preventDefault(); openSearch(); }
        });
    }

    /* ---------- ask anything, from every page ---------- */

    const askBox = $("#ask");
    let conversation = null;
    const load = src => new Promise((done, failed) => document.head.append(el("script", {src, onload: done, onerror: () => failed(new Error("No connection. Check your internet and try again."))})));

    /** Opens the small window. With a question it is sent at once. The scripts for it come with the first click. */
    async function ask(question = "") {
        if (!askBox) { // the home page and the mentor page have their own, bigger one
            const big = $("#question");
            big.value = question;
            if (question) big.form.requestSubmit(); else big.focus();
            return;
        }
        if (!askBox.open) askBox.showModal();
        $("textarea", askBox).focus();
        const error = $(".error", askBox);
        try {
            conversation ||= (async () => {
                if (typeof C2JHelper === "undefined") await load(askBox.dataset.helper);
                if (typeof C2JAsk === "undefined") await load(askBox.dataset.ask);
                return C2JAsk({board: askBox, page: document.title});
            })();
            (await conversation)(question);
        } catch (problem) { conversation = null; error.textContent = problem.message; }
    }
    if (askBox) {
        $("#askAny").addEventListener("click", () => ask());
        $("[data-close]", askBox).addEventListener("click", () => askBox.close());
        askBox.addEventListener("click", event => { if (event.target === askBox) askBox.close(); });
    }

    /* ---------- language of the site ---------- */

    $$("a[data-code]").forEach(a => a.addEventListener("click", () => store.set("site-language", a.dataset.code)));
    document.addEventListener("click", event => { const pick = $(".lang-pick[open]"); if (pick && !pick.contains(event.target)) pick.open = false; });

    const inOwnLanguage = $(`.lang-pick a[data-code="${PREFIX.slice(1) || "en"}"]`);
    $$("select[name=explainIn]").forEach(select => {
        const option = [...select.options].find(o => o.value.includes(inOwnLanguage?.textContent || "English"));
        if (option) select.value = option.value;
    });

    // Offer the visitor's own language once. Never switch without asking.
    const mine = !PREFIX && !store.get("site-language") && navigator.languages?.map(l => l.slice(0, 2)).find(l => l !== "en");
    const offer = mine && $(`.lang-pick a[data-code="${mine}"]`);
    const INVITE = {hi: "यह साइट हिन्दी में भी है।", bn: "এই সাইট বাংলাতেও আছে।", mr: "ही साइट मराठीतही आहे.", te: "ఈ సైట్ తెలుగులో కూడా ఉంది.", ta: "இந்தத் தளம் தமிழிலும் உள்ளது.", gu: "આ સાઇટ ગુજરાતીમાં પણ છે.", es: "Este sitio también está en español.", ur: "یہ سائٹ اردو میں بھی ہے۔"};
    if (offer) $(".top").after(el("div", {class: "offer", lang: mine, dir: mine === "ur" ? "rtl" : "ltr"}, el("span", {}, INVITE[mine]),
        el("a", {class: "button small", href: offer.getAttribute("href"), hreflang: mine, onclick: () => store.set("site-language", mine)}, offer.textContent),
        el("button", {class: "link", type: "button", onclick: event => { store.set("site-language", "en"); event.target.parentElement.remove(); }}, "Stay in English")));

    // Fonts arrive after the page is readable.
    $$("link[data-fonts]").forEach(link => link.media = "all");

    $("[data-clear-drafts]")?.addEventListener("click", event => {
        if (!confirm(t("Delete your resume, plan, lessons and drafts from this browser? This cannot be undone."))) return;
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

    return {$, $$, el, list, rich, t, link, locale, ask, request, post, postOnce, known, near, ai, openInTutor, busy, copyButton, store, remember, resumeText};
})();
