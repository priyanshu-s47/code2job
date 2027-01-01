/* Draws a resume exactly as the PDF prints it. Markup and class names match templates/export/resume.html,
   and the look comes from css/paper.css, which the PDF uses too. */
const C2JPaper = (() => {
    const {$, el} = C2J;
    const ICONS = JSON.parse($("#icons").textContent);
    const FONTS = {lato: "Lato", source: "Source Sans Pro", sans: "Liberation Sans", serif: "Liberation Serif"};
    const TITLES = {summary: "Summary", skills: "Skills", experience: "Experience", projects: "Projects", education: "Education", extras: "Additional Information"};

    const WORKER = ["summary", "skills", "experience", "projects", "education", "extras"];
    const STUDENT = ["summary", "education", "projects", "skills", "experience", "extras"];
    const look = (name, about, design) => ({name, about, design: {layout: "single", header: "left", heading: "line", skills: "rows", links: "address",
        font: "lato", accent: "#1f4e8c", size: 10, spacing: 1, margin: 16, order: WORKER, side: [], titles: {}, ...design}});

    /* A template is only a set of choices. To add one, add a line here. */
    const LOOKS = [
        look("Clean", "Safe for every job", {}),
        look("Student", "Projects and studies first", {heading: "bar", font: "source", size: 10.5, accent: "#0c6b4c", order: STUDENT}),
        look("Classic", "Banks, law, government", {font: "serif", header: "center", accent: "#222222", size: 10.5}),
        look("Developer", "Skills you can see at once", {skills: "tags", links: "name", font: "source", size: 10.5, accent: "#5b3a8c", heading: "plain", order: ["summary", "skills", "projects", "experience", "education", "extras"]}),
        look("Two columns", "Skills and studies on the side", {layout: "sidebar", accent: "#0b6470", side: ["skills", "education", "extras"]}),
        look("Banner", "A strong first look", {header: "band", heading: "plain", accent: "#1d3557"}),
        look("Split", "Contact details on the right", {header: "split", heading: "line", font: "source", size: 10.5, accent: "#8f1d3a"}),
        look("Soft", "Calm, easy to scan", {heading: "box", accent: "#9a4a14", spacing: 1.05}),
        look("Compact", "Lots to say on one page", {font: "sans", size: 9, spacing: 0.75, margin: 13, accent: "#222222"}),
        look("Manager", "For long experience", {font: "serif", header: "split", heading: "plain", size: 10.5, accent: "#1f4e8c", spacing: 1.1, margin: 18, order: ["summary", "experience", "skills", "education", "projects", "extras"]}),
        look("Bold columns", "Design and marketing", {layout: "sidebar", header: "band", heading: "plain", skills: "tags", links: "name", font: "source", size: 10.5, accent: "#b3361e", side: ["skills", "extras"]}),
        look("Airy", "One page with little text", {header: "center", heading: "plain", font: "lato", size: 11, spacing: 1.3, margin: 20, accent: "#0c6b4c"})
    ];

    const SAMPLE = {
        fullName: "Priya Sharma", headline: "Java Backend Developer", email: "priya@example.com", phone: "+91 98765 43210", location: "Pune, India",
        links: ["linkedin.com/in/priya-sharma", "github.com/priya-sharma"],
        summary: "Computer science graduate who builds small, reliable web services in Java. Looking for a first backend role in a team that reviews code.",
        skills: [{name: "Languages", items: "Java, SQL, JavaScript"}, {name: "Frameworks", items: "Spring Boot, Hibernate"}, {name: "Tools", items: "Git, MySQL, Docker, Postman"}],
        experience: [{title: "Backend Intern", place: "Acme Software, Pune", dates: "Jan 2025 - Jun 2025", link: "", bullets: ["Built three REST endpoints for the invoice service", "Wrote tests for payment errors and fixed two bugs they found"]}],
        projects: [{title: "Hostel Complaint App", place: "Spring Boot, MySQL", dates: "2025", link: "github.com/priya-sharma/hostel", bullets: ["Students report problems and the warden closes them", "Used by 140 students in one hostel"]},
            {title: "College Fest Website", place: "Java, MySQL", dates: "2024", link: "", bullets: ["Built the registration page for the college fest"]}],
        education: [{title: "B.Tech in Computer Science", place: "ABC College, Pune", dates: "2021 - 2025", link: "", bullets: ["CGPA 8.1"]}],
        extras: ["Won second prize in a state-level hackathon", "English, Hindi, Marathi"]
    };

    /* ---------- links, the same rules as PaperLink.java ---------- */

    const LINK = /^(.*?)[\s:|-]*((?:https?:\/\/)?(?:[\w-]+\.)+[a-zA-Z]{2,}(?:[/?#]\S*)?)$/;
    function link(raw, style, project) {
        const match = LINK.exec(raw.trim());
        if (!match) return {icon: "link", text: raw};
        const short = match[2].replace(/^https?:\/\//, "").replace(/^www\./, "").replace(/\/+$/, "");
        const host = short.replace(/[/?#].*$/, "").toLowerCase();
        const icon = host.endsWith("linkedin.com") ? "linkedin" : host.endsWith("github.com") ? "github" : "link";
        const name = icon === "linkedin" ? "LinkedIn" : icon === "github" ? (project ? "View the code" : "GitHub") : project ? "Open the project" : host;
        return {icon, text: match[1].trim() || (style === "address" ? short : name)};
    }

    function icon(name, size) {
        const NS = "http://www.w3.org/2000/svg";
        const svg = document.createElementNS(NS, "svg");
        for (const [k, v] of Object.entries({class: "cv-icon", width: Math.round(size * 1.25), height: Math.round(size * 1.25), viewBox: "0 0 16 16", "aria-hidden": "true"})) svg.setAttribute(k, v);
        const path = document.createElementNS(NS, "path");
        path.setAttribute("d", ICONS[name]);
        svg.append(path);
        return svg;
    }

    const tint = hex => "#" + [1, 3, 5].map(i => Math.round(255 - (255 - parseInt(hex.slice(i, i + 2), 16)) * 0.1).toString(16).padStart(2, "0")).join("");

    /**
     * Fills sheet with the resume. With hooks, every text can be edited in place:
     * text(node, object, key) makes a field editable, and the tools functions add small buttons.
     */
    function draw(sheet, {resume: r, design: d, custom = []}, hooks) {
        const text = (tag, cls, object, key, hint) => {
            const node = el(tag, {class: cls}, object[key] || "");
            hooks?.text(node, object, key, hint);
            return node;
        };
        // Grey hints appear only while something is still completely empty, so the page looks like the print.
        const has = value => value || (hooks && !r.fullName);
        const item = (name, ...content) => el("span", {class: "cv-item"}, icon(name, d.size), content);
        const openForm = (raw, project) => {
            const shown = link(raw, d.links, project);
            const node = el("span", {class: hooks ? "cv-go" : ""}, shown.text);
            hooks?.go(node, raw);
            return [icon(shown.icon, d.size), node];
        };

        const head = el("div", {class: "cv-head"},
            el("div", {class: "cv-who"}, text("div", "cv-name", r, "fullName", "Your name"), has(r.headline) ? text("div", "cv-role", r, "headline", "The job you want") : null),
            el("div", {class: "cv-contact"}, [["mail", "email", "Email"], ["phone", "phone", "Phone"], ["pin", "location", "City"]]
                    .filter(([, key]) => has(r[key])).flatMap(([name, key, hint]) => [item(name, text("span", "", r, key, hint)), " "]),
                r.links.filter(Boolean).flatMap(raw => [el("span", {class: "cv-item"}, openForm(raw, false)), " "])));

        const bullets = (owner, key, at) => {
            const list = owner[key] || [];
            return list.length ? el("ul", {class: "cv-list"}, list.map((_, i) => {
                const li = text("li", "", list, i, "Write one point");
                hooks?.bullet(li, list, i, at);
                return li;
            })) : null;
        };

        function section(id) {
            const own = custom.find(c => c.id === id);
            let body;
            if (id === "summary") body = has(r.summary) && text("div", "cv-p", r, "summary", "Two or three lines about you");
            else if (id === "skills") body = r.skills.length && r.skills.map(g => d.skills === "tags"
                ? el("div", {class: "cv-tags"}, g.items.split(/\s*,\s*/).filter(Boolean).flatMap(t => [el("span", {class: "cv-tag"}, t), " "]))
                : el("div", {class: "cv-skill"}, g.name ? [el("b", {}, text("span", "", g, "name"), ": ")] : null, text("span", "", g, "items", "Java, SQL, Git")));
            else if (TITLES[id] && id !== "extras") body = r[id].length && r[id].filter(e => hooks || e.title || e.place || e.bullets?.length).map((e, i) => {
                const blank = hooks && !e.title && !e.place;
                const node = el("div", {class: `cv-entry${i ? "" : " first"}`},
                    el("div", {class: "cv-row"}, text("div", "cv-title", e, "title", "Title"), e.dates || hooks ? text("div", "cv-date", e, "dates", "Dates") : null),
                    e.place || e.link || blank ? el("div", {class: "cv-place"}, text("span", "", e, "place", id === "projects" ? "Tools you used" : "Where"),
                        e.link ? [" ", el("span", {class: `cv-link${e.place ? "" : " alone"}`}, openForm(e.link, true))] : null) : null,
                    bullets(e, "bullets", `${id}.${i}`));
                hooks?.entry(node, id, r[id].indexOf(e));
                return node;
            });
            else body = bullets(own || r, own ? "items" : "extras", id);
            if (!body && !(hooks && own)) return null;

            const title = own ? text("div", "cv-h", own, "title", "Section title") : (() => {
                const shown = {title: d.titles[id] || TITLES[id]};
                const node = el("div", {class: "cv-h"}, shown.title);
                hooks?.title(node, id);
                return node;
            })();
            const node = el("div", {class: "cv-sec"}, title, body);
            hooks?.section(node, id);
            return node;
        }

        const inSide = d.layout === "sidebar" ? d.order.filter(id => d.side.includes(id)) : [];
        const side = inSide.map(section).filter(Boolean);
        const cv = el("div", {class: `cv ${d.layout} top-${d.header} h-${d.heading}`}, head, el("div", {class: "cv-cols"},
            el("div", {class: "cv-main"}, d.order.filter(id => !inSide.includes(id)).map(section)),
            side.length ? el("div", {class: "cv-side"}, side) : null));

        for (const [name, value] of Object.entries({"--accent": d.accent, "--tint": tint(d.accent), "--font": `"${FONTS[d.font]}", "Liberation Sans", Arial, "Nirmala UI", sans-serif`,
            "--size": `${d.size}pt`, "--gap": d.spacing, "--line": 1.2 + 0.2 * d.spacing})) cv.style.setProperty(name, value);
        if (hooks) cv.classList.add("can-edit");
        sheet.style.padding = `${d.margin}mm`;
        sheet.replaceChildren(cv);
        return cv;
    }

    /** How many printed pages this needs, and how full the last one is. */
    function measure(sheet, margin) {
        const cv = sheet.firstElementChild;
        const mm = cv.getBoundingClientRect().height / sheet.getBoundingClientRect().width * 210;
        const perPage = 297 - 2 * margin;
        const pages = Math.max(1, Math.ceil((mm - 1) / perPage));
        return {pages, perPage, last: (mm - (pages - 1) * perPage) / perPage};
    }

    return {LOOKS, SAMPLE, TITLES, draw, measure};
})();
