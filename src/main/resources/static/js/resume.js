(() => {
    const {$, $$, el, list, request, post, busy, store, remember} = C2J;

    const ACCENTS = {Blue: "#2447d8", Green: "#12704a", Maroon: "#8f1d3a", Teal: "#0b6470", Black: "#222222"};
    const LISTS = {experience: "Experience", projects: "Projects", education: "Education"};
    const EMPTY = {fullName: "", headline: "", email: "", phone: "", location: "", links: [], summary: "",
        experience: [], projects: [], education: [], skills: [], extras: []};

    const start = $("#start");
    const builder = $("#builder");
    const editor = $("#editor");
    const paper = $("#paper");
    const draftForm = $("#draftForm");

    let state = {resume: structuredClone(EMPTY), questions: [], style: "modern", accent: ACCENTS.Blue};

    /* ---------- start ---------- */

    remember(draftForm, "resume-notes");

    draftForm.addEventListener("submit", event => {
        event.preventDefault();
        busy($("[type=submit]", draftForm), "Writing your resume", $(".error", draftForm), async () => {
            const draft = await post("/api/resume/draft", {notes: draftForm.notes.value, targetRole: draftForm.targetRole.value});
            open({...state, resume: {...EMPTY, ...draft.resume}, questions: draft.questions || []});
        });
    });

    $("#blank").addEventListener("click", () => {
        const resume = structuredClone(EMPTY);
        resume.headline = draftForm.targetRole.value;
        for (const key of Object.keys(LISTS)) resume[key].push(blankEntry());
        open({...state, resume, questions: []});
    });

    function open(next) {
        state = next;
        start.hidden = $("#startIntro").hidden = true;
        builder.hidden = false;
        builder.dataset.view = "edit";
        drawBar();
        drawEditor();
        changed();
        window.scrollTo(0, 0);
    }

    /* ---------- editor ---------- */

    const blankEntry = () => ({title: "", place: "", dates: "", link: "", bullets: []});
    const lines = text => text.split("\n").map(line => line.replace(/^\s*[-•*]\s*/, "").trim()).filter(Boolean);

    function changed() {
        store.set("resume", state);
        drawPaper();
    }

    let ids = 0;

    /** A labelled field bound to target[key]. read/write convert between text and the stored value. */
    function field(label, target, key, {rows, placeholder, help, read = v => v || "", write = v => v} = {}) {
        const id = `f${++ids}`;
        const input = el(rows ? "textarea" : "input", {id, placeholder: placeholder || "", value: read(target[key])});
        if (rows) input.rows = rows;
        input.addEventListener("input", () => { target[key] = write(input.value); changed(); });
        return el("div", {class: "field"}, el("label", {htmlFor: id}, label), input, help ? el("span", {class: "help"}, help) : null);
    }

    const asLines = {read: v => (v || []).join("\n"), write: lines};

    /** Offers three rewrites of the text in a field. */
    function improve(box) {
        const input = $("textarea", box);
        const options = el("div", {class: "options"});
        const error = el("p", {class: "error", role: "alert"});
        const button = el("button", {class: "button quiet small", type: "button"}, "Suggest better wording");
        button.addEventListener("click", () => busy(button, "Writing", error, async () => {
            const reply = await post("/api/resume/improve", {text: input.value, targetRole: state.resume.headline});
            options.replaceChildren(el("strong", {}, "Click one to use it"), ...(reply.options || []).map(option =>
                el("button", {type: "button", onclick: () => {
                    input.value = option;
                    input.dispatchEvent(new Event("input"));
                    options.replaceChildren();
                }}, option)));
        }));
        box.append(el("div", {class: "entry-tools"}, button), error, options);
        return box;
    }

    function section(title, isOpen, ...content) {
        return el("details", {open: isOpen}, el("summary", {}, title), el("div", {class: "section-body"}, content));
    }

    function entrySection(key) {
        const items = state.resume[key];
        const names = {
            experience: ["Job title", "Company and city", "Add a job"],
            projects: ["Project name", "Tools you used", "Add a project"],
            education: ["Degree or class", "College or school", "Add education"]
        }[key];

        const redraw = () => {
            editor.replaceChild(entrySection(key), node);
            changed();
        };
        const move = (from, to) => { items.splice(to, 0, ...items.splice(from, 1)); redraw(); };

        const boxes = items.map((entry, i) => {
            const bullets = field(key === "education" ? "Grade or details" : "What you did", entry, "bullets",
                {rows: key === "education" ? 2 : 4, help: "One point per line", ...asLines});
            return el("div", {class: "entry-box"},
                field(names[0], entry, "title"),
                el("div", {class: "row"}, field(names[1], entry, "place"), field("Dates", entry, "dates", {placeholder: "Jan 2024 - Present"})),
                key === "projects" ? field("Link", entry, "link", {placeholder: "github.com/you/project"}) : null,
                key === "education" ? bullets : improve(bullets),
                el("div", {class: "entry-tools"},
                    i > 0 ? el("button", {class: "link", type: "button", onclick: () => move(i, i - 1)}, "Move up") : null,
                    i < items.length - 1 ? el("button", {class: "link", type: "button", onclick: () => move(i, i + 1)}, "Move down") : null,
                    el("button", {class: "link", type: "button", onclick: () => { items.splice(i, 1); redraw(); }}, "Remove")));
        });
        const add = el("button", {class: "button quiet small", type: "button", onclick: () => { items.push(blankEntry()); redraw(); }}, names[2]);
        const node = section(LISTS[key], true, boxes, el("div", {}, add));
        return node;
    }

    function drawEditor() {
        const r = state.resume;
        editor.replaceChildren(...[
            state.questions.length ? el("div", {class: "asks"}, el("h2", {}, "Can you add these?"), list(state.questions, "pen")) : null,
            section("Your details", true,
                field("Full name", r, "fullName"),
                field("Role", r, "headline", {placeholder: "Java Backend Developer"}),
                el("div", {class: "row"}, field("Email", r, "email"), field("Phone", r, "phone")),
                field("City", r, "location"),
                field("Links", r, "links", {rows: 2, placeholder: "linkedin.com/in/you", help: "One per line", ...asLines})),
            section("Summary", true, improve(field("Two or three lines about you", r, "summary", {rows: 4}))),
            section("Skills", true, field("Skills by group", r, "skills", {
                rows: 5, help: "One group per line, like: Languages: Java, Python",
                read: groups => (groups || []).map(g => (g.name ? g.name + ": " : "") + g.items).join("\n"),
                write: text => lines(text).map(line => {
                    const at = line.indexOf(":");
                    return at < 0 ? {name: "", items: line} : {name: line.slice(0, at).trim(), items: line.slice(at + 1).trim()};
                })
            })),
            ...Object.keys(LISTS).map(entrySection),
            section("Certificates, awards, languages", true, field("Anything else worth showing", r, "extras", {rows: 3, help: "One per line", ...asLines})),
            el("button", {class: "link", type: "button", onclick: startAgain}, "Start again with new notes")
        ].filter(Boolean));
    }

    function startAgain() {
        if (!confirm("Start again? This resume will be removed from this browser.")) return;
        store.set("resume", null);
        builder.hidden = true;
        start.hidden = $("#startIntro").hidden = false;
        window.scrollTo(0, 0);
    }

    /* ---------- preview ---------- */

    function drawPaper() {
        const r = state.resume;
        const block = (title, ...content) => el("section", {}, el("h2", {}, title), content);
        const bullets = items => items?.length ? list(items) : null;

        paper.className = `paper ${state.style}`;
        paper.style.setProperty("--accent", state.accent);
        paper.replaceChildren(...[
            el("header", {},
                el("p", {class: "name"}, r.fullName || "Your name"),
                r.headline ? el("p", {class: "headline"}, r.headline) : null,
                el("p", {class: "contact"}, [r.email, r.phone, r.location, ...r.links].filter(Boolean).map(part => el("span", {}, part)))),
            r.summary ? block("Summary", el("p", {}, r.summary)) : null,
            r.skills.some(g => g.items) ? block("Skills", r.skills.filter(g => g.items).map(g => el("p", {}, g.name ? el("b", {}, g.name + ": ") : null, g.items))) : null,
            ...Object.entries(LISTS).map(([key, title]) => {
                const entries = r[key].filter(e => e.title || e.place || e.bullets?.length);
                return entries.length ? block(title, entries.map(e => el("div", {class: "entry"},
                    el("div", {class: "entry-head"}, el("h3", {}, e.title), el("span", {class: "dates"}, e.dates)),
                    e.place || e.link ? el("p", {class: "place"}, [e.place, e.link].filter(Boolean).join("  |  ")) : null,
                    bullets(e.bullets)))) : null;
            }),
            r.extras.length ? block("Additional Information", bullets(r.extras)) : null
        ].filter(Boolean));
    }

    /* ---------- toolbar ---------- */

    function drawBar() {
        $$("[data-style]").forEach(button => button.setAttribute("aria-pressed", button.dataset.style === state.style));
        $("#accents").replaceChildren(...Object.entries(ACCENTS).map(([name, value]) => {
            const button = el("button", {type: "button", title: name, "aria-label": name, "aria-pressed": String(value === state.accent),
                onclick: () => { state.accent = value; drawBar(); changed(); }});
            button.style.setProperty("--swatch", value);
            return button;
        }));
    }

    $$("[data-style]").forEach(button => button.addEventListener("click", () => {
        state.style = button.dataset.style;
        drawBar();
        changed();
    }));

    $$("[data-view]", builder).forEach(button => button.addEventListener("click", () => {
        builder.dataset.view = button.dataset.view;
        $$("[data-view]", builder).forEach(other => other.setAttribute("aria-pressed", other === button));
    }));

    $$("[data-download]").forEach(button => button.addEventListener("click", () =>
        busy(button, "Preparing", $(".builder-bar .error"), async () => {
            const response = await request(`/api/resume/${button.dataset.download}`, {resume: state.resume, style: state.style, accent: state.accent});
            const url = URL.createObjectURL(await response.blob());
            const name = state.resume.fullName.trim().replace(/[^\p{L}\p{M}\p{N}]+/gu, "-") || "My";
            el("a", {href: url, download: `${name}-Resume.${button.dataset.download}`}).click();
            setTimeout(() => URL.revokeObjectURL(url), 10000);
        })));

    // Last, because the editor needs everything above.
    const saved = store.get("resume");
    if (saved?.resume) open(saved);
})();
