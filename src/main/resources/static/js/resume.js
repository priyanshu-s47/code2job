(() => {
    const {$, $$, el, list, request, post, busy, store, remember} = C2J;
    const {LOOKS, SAMPLE, TITLES, draw, measure} = C2JPaper;

    const ACCENTS = {Blue: "#1f4e8c", Green: "#0c6b4c", Teal: "#0b6470", Purple: "#5b3a8c", Maroon: "#8f1d3a", Orange: "#9a4a14", Navy: "#1d3557", Black: "#222222"};
    const LISTS = ["experience", "projects", "education"];
    const EMPTY = {fullName: "", headline: "", email: "", phone: "", location: "", links: [], summary: "",
        experience: [], projects: [], education: [], skills: [], extras: []};
    const EXAMPLES = {
        en: "My name is Priya, I live in Pune. I finished B.Tech in computer science in 2025 from ABC College with 8.1 CGPA. I made a hostel complaint app in Spring Boot and MySQL where students log problems and the warden closes them. I know Java, SQL, Git...",
        hi: "मेरा नाम प्रिया है, मैं पुणे में रहती हूँ। 2025 में ABC कॉलेज से कंप्यूटर साइंस में B.Tech किया, 8.1 CGPA। मैंने हॉस्टल की शिकायतों के लिए एक ऐप बनाया, Spring Boot और MySQL से। मुझे Java, SQL और Git आता है...",
        hg: "mera naam Priya hai, Pune mein rehti hoon. 2025 mein ABC College se B.Tech CS kiya, 8.1 CGPA. hostel complaint app banaya Spring Boot aur MySQL se, students problem likhte hain aur warden close karta hai. Java, SQL, Git aata hai...",
        ta: "என் பெயர் பிரியா, புனேயில் வசிக்கிறேன். 2025-ல் ABC கல்லூரியில் B.Tech முடித்தேன், CGPA 8.1. Spring Boot, MySQL வைத்து விடுதி புகார் செயலி ஒன்றை உருவாக்கினேன். Java, SQL, Git தெரியும்...",
        bn: "আমার নাম প্রিয়া, পুনেতে থাকি। ২০২৫ সালে ABC কলেজ থেকে B.Tech শেষ করেছি, CGPA 8.1। Spring Boot আর MySQL দিয়ে হোস্টেলের অভিযোগের একটা অ্যাপ বানিয়েছি। Java, SQL, Git জানি...",
        es: "Me llamo Priya y vivo en Pune. Terminé ingeniería informática en 2025 en ABC College con nota 8.1. Hice una app para las quejas de la residencia con Spring Boot y MySQL. Sé Java, SQL y Git..."
    };

    const start = [$("#start"), $("#startIntro"), $("#gallery")];
    const builder = $("#builder");
    const write = $("#p-write");
    const paper = $("#paper");
    const draftForm = $("#draftForm");

    const copy = value => structuredClone(value);
    let state = {resume: copy(EMPTY), questions: [], design: copy(LOOKS[0].design), look: LOOKS[0].name, custom: []};

    /* ---------- start ---------- */

    remember(draftForm, "resume-notes");

    const showExample = key => {
        draftForm.notes.placeholder = EXAMPLES[key];
        $$("[data-example]").forEach(b => b.setAttribute("aria-pressed", b.dataset.example === key));
    };
    $$("[data-example]").forEach(button => button.addEventListener("click", () => showExample(button.dataset.example)));
    showExample("en");

    draftForm.addEventListener("submit", event => {
        event.preventDefault();
        busy($("[type=submit]", draftForm), "Writing your resume", $(".error", draftForm), async () => {
            const draft = await post("/api/resume/draft", {notes: draftForm.notes.value, targetRole: draftForm.targetRole.value});
            open({...state, resume: {...copy(EMPTY), ...draft.resume}, questions: draft.questions || []});
        });
    });

    $("#blank").addEventListener("click", () => {
        const resume = copy(EMPTY);
        resume.headline = draftForm.targetRole.value;
        for (const key of LISTS) resume[key].push(blankEntry());
        open({...state, resume, questions: []});
    });

    /** Small pictures of each template, drawn by the same code as the real page. */
    function looks(resume, custom, onPick) {
        const mine = (store.get("templates") || []).map(t => ({...t, about: "Made by you", mine: true}));
        return [...mine, ...LOOKS].map(l => {
            const sheet = el("span", {class: "sheet-page"});
            draw(sheet, {resume, custom, design: l.mine ? l.design : {...l.design, order: [...l.design.order, ...custom.map(c => c.id)]}});
            return el("button", {class: "look", type: "button", "aria-pressed": String(l.name === state.look), onclick: () => onPick(l)},
                el("span", {class: "thumb", "aria-hidden": "true"}, sheet), el("strong", {}, l.name), el("small", {}, l.about));
        });
    }

    function drawGallery() {
        $("#galleryList").replaceChildren(...looks(SAMPLE, [], l => {
            state.look = l.name;
            state.design = copy(l.design);
            $$("#galleryList .look").forEach(b => b.setAttribute("aria-pressed", $("strong", b).textContent === l.name));
        }));
    }

    function open(next) {
        state = next;
        start.forEach(part => part.hidden = true);
        builder.hidden = false;
        drawWrite();
        drawDesign();
        drawSections();
        changed();
        window.scrollTo(0, 0);
    }

    /* ---------- saving and drawing ---------- */

    const blankEntry = () => ({title: "", place: "", dates: "", link: "", bullets: []});
    const lines = text => text.split("\n").map(line => line.replace(/^\s*[-•*]\s*/, "").trim()).filter(Boolean);
    const save = () => store.set("resume", state);

    function changed() {
        save();
        drawPaper();
    }

    function drawPaper() {
        draw(paper, state, hooks);
        showPages();
    }

    function showPages() {
        $$(".page-line", paper).forEach(line => line.remove());
        // On a phone the page is hidden while you write, and something hidden has no height to measure.
        if (!paper.offsetWidth) { $("#pageCount").textContent = ""; $("#fit").hidden = true; return; }
        const {pages, perPage, last} = measure(paper, state.design.margin);
        for (let p = 1; p < pages; p++) {
            const line = el("div", {class: "page-line"}, el("span", {}, `Page ${p + 1}`));
            line.style.top = `${state.design.margin + p * perPage}mm`;
            paper.append(line);
        }
        $("#pageCount").textContent = pages === 1 ? "1 page" : last < 0.22
            ? `${pages} pages, with only a few lines on the last one. The PDF pulls them back when it can.` : `${pages} pages`;
        const fit = $("#fit");
        fit.hidden = pages === 1;
        fit.textContent = pages === 2 ? "Fit it on 1 page" : `Fit it on ${pages - 1} pages`;
    }

    $("#fit").addEventListener("click", () => {
        const before = copy(state.design);
        const {pages} = measure(paper, before.margin);
        const d = state.design;
        for (let step = 1; step <= 12; step++) {
            d.spacing = Math.max(0.6, +(before.spacing * (1 - step * 0.035)).toFixed(2));
            d.size = Math.max(Math.min(before.size, 9), +(before.size * (1 - step * 0.012)).toFixed(2));
            drawPaper();
            if (measure(paper, d.margin).pages < pages) {
                drawDesign();
                return changed();
            }
        }
        state.design = before;
        changed();
        $("#pageCount").textContent = "There is too much text to fit and still be readable. Shorten the longest points, or hide a section.";
    });

    // Keep the page as wide as the space we have.
    const side = $(".paper-side");
    new ResizeObserver(() => {
        const room = side.clientWidth - parseFloat(getComputedStyle(side).paddingLeft) * 2;
        if (room > 0) { paper.style.zoom = Math.min(1.2, room / 794); showPages(); }
    }).observe(side);
    document.fonts.ready.then(() => { if (!builder.hidden) showPages(); });
    document.fonts.addEventListener?.("loadingdone", () => { if (!builder.hidden) showPages(); });

    /* ---------- editing on the page ---------- */

    let formTimer;
    const refreshForm = () => { clearTimeout(formTimer); formTimer = setTimeout(drawWrite, 400); };
    const tools = (...buttons) => {
        const bar = el("div", {class: "cv-tools"}, buttons.filter(Boolean).map(([label, name, action]) => el("button", {type: "button", "aria-label": name, title: name, onclick: action}, label)));
        bar.contentEditable = "false";
        return bar;
    };
    const redraw = () => { changed(); drawWrite(); drawSections(); };
    const swap = (items, a, b) => { [items[a], items[b]] = [items[b], items[a]]; redraw(); };

    function focusAt(at) {
        const node = $(`[data-at="${at}"]`, paper);
        if (!node) return;
        node.focus();
        getSelection().selectAllChildren(node);
        getSelection().collapseToEnd();
    }

    function editable(node, onText, hint) {
        node.setAttribute("contenteditable", "plaintext-only");
        // Older browsers do not know plaintext-only.
        if (node.contentEditable !== "plaintext-only") {
            node.contentEditable = "true";
            node.addEventListener("paste", event => {
                event.preventDefault();
                document.execCommand("insertText", false, event.clipboardData.getData("text/plain").replace(/\s+/g, " "));
            });
        }
        node.spellcheck = true;
        if (hint) node.dataset.hint = hint;
        node.addEventListener("input", () => { onText(node.textContent.replace(/\s*\n\s*/g, " ")); save(); showPages(); refreshForm(); });
        node.addEventListener("keydown", event => { if (event.key === "Enter" && !event.defaultPrevented) { event.preventDefault(); node.blur(); } });
    }

    const hooks = {
        text: (node, object, key, hint) => editable(node, value => object[key] = value, hint),
        title: (node, id) => editable(node, value => { state.design.titles[id] = value; }, TITLES[id]),

        bullet(node, items, i, at) {
            node.dataset.at = `${at}.${i}`;
            node.addEventListener("keydown", event => {
                if (event.key === "Enter") {
                    event.preventDefault();
                    items.splice(i + 1, 0, "");
                    redraw();
                    focusAt(`${at}.${i + 1}`);
                } else if (event.key === "Backspace" && !node.textContent) {
                    event.preventDefault();
                    items.splice(i, 1);
                    redraw();
                    focusAt(`${at}.${Math.max(0, i - 1)}`);
                }
            });
        },

        /** Links are changed in the form, because the page shows a short version of them. */
        go: (node, raw) => node.addEventListener("click", () => {
            showTab("write");
            builder.dataset.view = "edit";
            const field = $$("input, textarea", write).find(f => f.value.split("\n").includes(raw));
            if (field) { field.closest("details").open = true; field.focus(); field.scrollIntoView({block: "center"}); }
        }),

        entry(node, id, i) {
            const items = state.resume[id];
            node.append(tools(
                i > 0 && ["↑", "Move up", () => swap(items, i, i - 1)],
                i < items.length - 1 && ["↓", "Move down", () => swap(items, i, i + 1)],
                ["Add a point", "Add a point", () => { items[i].bullets = [...(items[i].bullets || []), ""]; redraw(); focusAt(`${id}.${i}.${items[i].bullets.length - 1}`); }],
                ["Delete", "Delete this entry", () => { items.splice(i, 1); redraw(); }]));
        },

        section(node, id) {
            const order = state.design.order;
            const i = order.indexOf(id);
            const own = state.custom.find(c => c.id === id);
            const add = LISTS.includes(id) ? ["Add entry", "Add an entry", () => { state.resume[id].push(blankEntry()); redraw(); }]
                : own || id === "extras" ? ["Add a point", "Add a point", () => { const items = own ? own.items : state.resume.extras; items.push(""); redraw(); focusAt(`${id}.${items.length - 1}`); }] : null;
            node.append(tools(
                i > 0 && ["↑", "Move section up", () => swap(order, i, i - 1)],
                i < order.length - 1 && ["↓", "Move section down", () => swap(order, i, i + 1)],
                add, ["Hide", "Hide this section", () => { order.splice(i, 1); redraw(); }]));
        }
    };

    /* ---------- Write ---------- */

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

    const openParts = {};
    function part(title, isOpen, ...content) {
        const node = el("details", {open: openParts[title] ?? isOpen}, el("summary", {}, title), el("div", {class: "section-body"}, content));
        node.addEventListener("toggle", () => openParts[title] = node.open);
        return node;
    }

    const NAMES = {
        experience: ["Job title", "Company and city", "Add a job"],
        projects: ["Project name", "Tools you used", "Add a project"],
        education: ["Degree or class", "College or school", "Add education"]
    };

    function entries(key) {
        const items = state.resume[key];
        const [first, second, add] = NAMES[key];
        return part(TITLES[key], key !== "education", items.map((entry, i) => {
            const bullets = field(key === "education" ? "Grade or details" : "What you did", entry, "bullets",
                {rows: key === "education" ? 2 : 4, help: "One point per line", ...asLines});
            return el("div", {class: "entry-box"},
                field(first, entry, "title"),
                el("div", {class: "row"}, field(second, entry, "place"), field("Dates", entry, "dates", {placeholder: "Jan 2024 - Present"})),
                key === "projects" ? field("Link", entry, "link", {placeholder: "github.com/you/project"}) : null,
                key === "education" ? bullets : improve(bullets),
                el("div", {class: "entry-tools"},
                    i > 0 ? el("button", {class: "link", type: "button", onclick: () => swap(items, i, i - 1)}, "Move up") : null,
                    i < items.length - 1 ? el("button", {class: "link", type: "button", onclick: () => swap(items, i, i + 1)}, "Move down") : null,
                    el("button", {class: "link", type: "button", onclick: () => { items.splice(i, 1); redraw(); }}, "Remove")));
        }), el("div", {}, el("button", {class: "button quiet small", type: "button", onclick: () => { items.push(blankEntry()); redraw(); }}, add)));
    }

    function drawWrite() {
        const r = state.resume;
        write.replaceChildren(...[
            state.questions.length ? el("div", {class: "asks"}, el("h2", {}, "Can you add these?"), list(state.questions)) : null,
            part("Your details", true,
                field("Full name", r, "fullName"),
                field("Role", r, "headline", {placeholder: "Java Backend Developer"}),
                el("div", {class: "row"}, field("Email", r, "email"), field("Phone", r, "phone")),
                field("City", r, "location"),
                field("Links", r, "links", {rows: 3, placeholder: "linkedin.com/in/you", help: "One per line. To give a link your own name, write it first: My blog example.com", ...asLines})),
            part("Summary", true, improve(field("Two or three lines about you", r, "summary", {rows: 4}))),
            part("Skills", true, field("Skills by group", r, "skills", {
                rows: 5, help: "One group per line, like: Languages: Java, Python",
                read: groups => (groups || []).map(g => (g.name ? g.name + ": " : "") + g.items).join("\n"),
                write: text => lines(text).map(line => {
                    const at = line.indexOf(":");
                    return at < 0 ? {name: "", items: line} : {name: line.slice(0, at).trim(), items: line.slice(at + 1).trim()};
                })
            })),
            ...LISTS.map(entries),
            part("Certificates, awards, languages", false, field("Anything else worth showing", r, "extras", {rows: 3, help: "One per line", ...asLines})),
            ...state.custom.map(own => part(own.title || "Your section", true, field("Points", own, "items", {rows: 4, help: "One per line", ...asLines}))),
            el("button", {class: "link", type: "button", onclick: startAgain}, "Start again with new notes")
        ].filter(Boolean));
    }

    function startAgain() {
        if (!confirm("Start again? This resume will be removed from this browser.")) return;
        store.set("resume", null);
        builder.hidden = true;
        start.forEach(part => part.hidden = false);
        drawGallery();
        window.scrollTo(0, 0);
    }

    /* ---------- Design ---------- */

    function pick(title, key, options) {
        return el("fieldset", {}, el("legend", {}, title), el("div", {class: "choices"}, Object.entries(options).map(([value, label]) =>
            el("button", {type: "button", "aria-pressed": String(state.design[key] === value), onclick: event => {
                state.design[key] = value;
                [...event.currentTarget.parentElement.children].forEach(b => b.setAttribute("aria-pressed", b === event.currentTarget));
                changed();
                if (key === "layout") drawSections();
            }}, label))));
    }

    function slider(label, key, min, max, step) {
        const id = `s-${key}`;
        const input = el("input", {type: "range", id, min, max, step});
        input.value = state.design[key];
        input.addEventListener("input", () => { state.design[key] = Number(input.value); changed(); });
        return el("div", {class: "slider"}, el("label", {htmlFor: id}, label), input);
    }

    function useLook(l) {
        const now = state.design;
        const all = [...Object.keys(TITLES), ...state.custom.map(c => c.id)];
        const hidden = all.filter(id => !now.order.includes(id));
        const order = [...l.design.order, ...all.filter(id => !l.design.order.includes(id))].filter(id => all.includes(id) && !hidden.includes(id));
        state.design = {...copy(l.design), order, titles: {...l.design.titles, ...now.titles}};
        state.look = l.name;
        changed();
        drawDesign();
        drawSections();
    }

    function drawDesign() {
        const d = state.design;
        const named = Object.values(ACCENTS).includes(d.accent);
        const own = el("input", {type: "color", "aria-label": "Your own colour", title: "Your own colour", value: d.accent});
        own.style.setProperty("--swatch", named ? "#ffffff" : d.accent);
        own.addEventListener("input", () => { d.accent = own.value; changed(); });

        const name = el("input", {id: "templateName", maxLength: 30, placeholder: "My template"});
        const saved = el("p", {class: "help", role: "status"});
        const mine = store.get("templates") || [];

        $("#p-design").replaceChildren(
            el("h3", {}, "Templates"),
            el("div", {class: "gallery-list"}, looks(state.resume.fullName ? state.resume : SAMPLE, state.resume.fullName ? state.custom : [], useLook)),
            el("h3", {}, "Make it yours"),
            el("fieldset", {}, el("legend", {}, "Colour"), el("div", {class: "swatches"}, Object.entries(ACCENTS).map(([label, value]) => {
                const button = el("button", {type: "button", title: label, "aria-label": label, "aria-pressed": String(value === d.accent), onclick: () => { d.accent = value; changed(); drawDesign(); }});
                button.style.setProperty("--swatch", value);
                return button;
            }), own)),
            pick("Letters", "font", {lato: "Friendly", source: "Modern", sans: "Plain", serif: "Traditional"}),
            pick("Top of the page", "header", {left: "Left", center: "Centred", split: "Two sides", band: "Colour band"}),
            pick("Section titles", "heading", {line: "Line", plain: "Plain", bar: "Side bar", box: "Soft box"}),
            pick("Columns", "layout", {single: "One", sidebar: "Two"}),
            pick("Skills", "skills", {rows: "In rows", tags: "As labels"}),
            pick("Links", "links", {address: "Show address", name: "Show name"}),
            slider("Text size", "size", 8.5, 12.5, 0.25), slider("Spacing", "spacing", 0.6, 1.6, 0.05), slider("Page edge", "margin", 10, 26, 1),
            el("h3", {}, "Save as my template"),
            el("p", {class: "help"}, "Happy with the look? Save it and use it for your next resume."),
            el("div", {class: "ask-line"}, el("label", {class: "sr", htmlFor: "templateName"}, "Template name"), name,
                el("button", {class: "button small", type: "button", onclick: () => {
                    const label = name.value.trim() || `My template ${mine.length + 1}`;
                    const standard = copy(state.design);
                    standard.order = [...standard.order.filter(id => TITLES[id])];
                    standard.side = standard.side.filter(id => TITLES[id]);
                    store.set("templates", [{name: label, design: standard}, ...mine.filter(t => t.name !== label)].slice(0, 12));
                    state.look = label;
                    save();
                    drawDesign();
                    $("#p-design [role=status]").textContent = `Saved. "${label}" is now the first template above.`;
                }}, "Save")), saved,
            mine.length ? el("div", {class: "entry-tools"}, mine.map(t => el("button", {class: "link", type: "button", onclick: () => {
                if (!confirm(`Delete the template "${t.name}"?`)) return;
                store.set("templates", mine.filter(o => o !== t));
                drawDesign();
            }}, `Delete "${t.name}"`))) : "");
    }

    /* ---------- Sections ---------- */

    function drawSections() {
        const d = state.design;
        const all = [...Object.keys(TITLES), ...state.custom.map(c => c.id)];
        const rows = [...d.order.filter(id => all.includes(id)), ...all.filter(id => !d.order.includes(id))];
        let dragged = null;

        const row = id => {
            const own = state.custom.find(c => c.id === id);
            const at = d.order.indexOf(id);
            const title = el("input", {type: "text", "aria-label": "Section title", maxLength: 80, value: own ? own.title : d.titles[id] || TITLES[id]});
            title.addEventListener("input", () => { if (own) own.title = title.value; else d.titles[id] = title.value; changed(); });
            const inSide = el("input", {type: "checkbox", checked: d.side.includes(id)});
            inSide.addEventListener("change", () => { d.side = inSide.checked ? [...d.side, id] : d.side.filter(s => s !== id); changed(); });

            const grip = el("span", {class: "grip", "aria-hidden": "true", title: "Drag to move"}, "⋮⋮");
            const li = el("li", {class: at < 0 ? "off" : ""}, grip, title,
                el("div", {class: "icon-buttons"},
                    el("button", {type: "button", "aria-label": "Move up", disabled: at < 1, onclick: () => swap(d.order, at, at - 1)}, "↑"),
                    el("button", {type: "button", "aria-label": "Move down", disabled: at < 0 || at === d.order.length - 1, onclick: () => swap(d.order, at, at + 1)}, "↓"),
                    el("button", {type: "button", onclick: () => { if (at < 0) d.order.push(id); else d.order.splice(at, 1); redraw(); }}, at < 0 ? "Show" : "Hide")),
                d.layout === "sidebar" || own ? el("div", {class: "more entry-tools"},
                    d.layout === "sidebar" ? el("label", {}, inSide, " In the side column") : null,
                    own ? el("button", {class: "link", type: "button", onclick: () => {
                        if (own.items.some(Boolean) && !confirm(`Delete "${own.title}" and its text?`)) return;
                        state.custom = state.custom.filter(c => c !== own);
                        d.order = d.order.filter(o => o !== id);
                        redraw();
                    }}, "Delete") : null) : null);

            // Only the handle starts a drag, so text in the title can still be selected.
            grip.addEventListener("pointerdown", () => li.draggable = at >= 0);
            li.addEventListener("dragstart", () => dragged = id);
            li.addEventListener("dragend", () => li.draggable = false);
            li.addEventListener("dragover", event => { if (dragged && at >= 0) { event.preventDefault(); li.classList.add("over"); } });
            li.addEventListener("dragleave", () => li.classList.remove("over"));
            li.addEventListener("drop", event => {
                event.preventDefault();
                if (!dragged || dragged === id) return;
                const from = d.order.indexOf(dragged);
                const [moved] = d.order.splice(from, 1);
                d.order.splice(at, 0, moved);
                redraw();
            });
            return li;
        };

        $("#p-sections").replaceChildren(
            el("p", {}, "Drag a section or use the arrows. Change a title by typing in it. Empty sections are never printed."),
            el("ul", {class: "parts"}, rows.map(row)),
            el("div", {}, el("button", {class: "button quiet small", type: "button", disabled: state.custom.length >= 10, onclick: () => {
                const id = `own${Date.now().toString(36)}`;
                state.custom.push({id, title: "Volunteering", items: [""]});
                d.order.push(id);
                redraw();
                const added = $(`[data-at="${id}.0"]`, paper);
                added?.scrollIntoView({block: "center"});
                focusAt(`${id}.0`);
            }}, "Add my own section")));
    }

    /* ---------- toolbar ---------- */

    const tabs = $$(".side-tabs button");
    function showTab(name) {
        tabs.forEach(tab => {
            const on = tab.id === `t-${name}`;
            tab.setAttribute("aria-selected", on);
            tab.tabIndex = on ? 0 : -1;
            $(`#${tab.getAttribute("aria-controls")}`).hidden = !on;
        });
        // The small pictures show the visitor's own text, so draw them fresh.
        if (name === "design") drawDesign();
    }
    tabs.forEach((tab, i) => {
        tab.addEventListener("click", () => showTab(tab.id.slice(2)));
        tab.addEventListener("keydown", event => {
            const step = {ArrowRight: 1, ArrowLeft: -1}[event.key];
            if (!step) return;
            const next = tabs[(i + step + tabs.length) % tabs.length];
            next.click();
            next.focus();
        });
    });

    $$(".view-switch [data-view]").forEach(button => button.addEventListener("click", () => {
        builder.dataset.view = button.dataset.view;
        $$(".view-switch [data-view]").forEach(other => other.setAttribute("aria-pressed", other === button));
        drawPaper();
    }));

    $$("[data-download]").forEach(button => button.addEventListener("click", () =>
        busy(button, "Preparing", $(".builder-bar .error"), async () => {
            const response = await request(`/api/resume/${button.dataset.download}`, {resume: state.resume, custom: state.custom, design: state.design});
            const url = URL.createObjectURL(await response.blob());
            const name = state.resume.fullName.trim().replace(/[^\p{L}\p{M}\p{N}]+/gu, "-") || "My";
            el("a", {href: url, download: `${name}-Resume.${button.dataset.download}`}).click();
            setTimeout(() => URL.revokeObjectURL(url), 10000);
        })));

    // Last, because the editor needs everything above.
    const saved = store.get("resume");
    if (saved?.resume) {
        // Resumes saved before there were designs had one of three styles.
        const old = LOOKS.find(l => l.name === {modern: "Clean", classic: "Classic", compact: "Compact"}[saved.style]) || LOOKS[0];
        open({custom: [], questions: [], look: old.name, design: {...copy(old.design), ...(saved.accent ? {accent: saved.accent} : {})}, ...saved, resume: {...copy(EMPTY), ...saved.resume}});
    } else drawGallery();
})();
