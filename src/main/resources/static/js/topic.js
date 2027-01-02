/* Topic pages of DSA and of every language: progress, the moving picture, and the question box. */
const C2JTopic = (() => {
    const {$, $$, el, link, post, postOnce, busy, store} = C2J;

    /* ---------- progress, kept in this browser ---------- */

    // course is "dsa" or a programming language. All languages share one place in the browser, their problems are called java/loops/...
    const course = $("main").dataset.course || "dsa", place = course === "dsa" ? "dsa" : "course", base = course === "dsa" ? "/dsa/" : "/learn/";
    const saved = {done: [], code: {}, lang: "python", ...store.get(place)};
    const save = () => store.set(place, saved);
    $$("[data-problem]").forEach(node => node.classList.toggle("done", saved.done.includes(node.dataset.problem)));

    /* ---------- pictures ---------- */

    const said = value => value === null ? "None" : value === true ? "True" : value === false ? "False" : typeof value === "string" ? value
        : Array.isArray(value) ? `[${value.map(said).join(", ")}]` : value.$c ? value.$c.map(said).join(" → ") || "None"
        : value.$t ? "node " + said(value.$t[0]) : value.$s ? `{${value.$s.map(said).join(", ")}}` : value.$d ? `{${value.$d.map(([k, v]) => said(k) + ": " + said(v)).join(", ")}}` : String(value);
    const svg = (tag, props, ...children) => {
        const node = document.createElementNS("http://www.w3.org/2000/svg", tag);
        for (const [key, value] of Object.entries(props)) node.setAttribute(key, value);
        node.append(...children.filter(child => child != null));
        return node;
    };
    const circle = (x, y, value, state) => svg("g", {class: "node " + state}, svg("circle", {cx: x, cy: y, r: 19}), svg("text", {x, y: y + 6}, said(value)));
    const picture = (width, height, name, parts) => svg("svg", {viewBox: `0 0 ${width} ${height}`, width, height, role: "img", "aria-label": name}, ...parts);

    /** A row of boxes with their positions. marks are the names of the fingers that point into it. */
    function boxes(values, old, marks, arrows) {
        const changed = Array.isArray(old) && old.length === values.length;
        // Between two edges is the part we still look at. The rest fades.
        const edge = names => marks.find(([name]) => names.includes(name))?.[1];
        const from = edge(["left", "low", "start"]) ?? 0, to = edge(["right", "high", "end"]) ?? values.length;
        return el("div", {class: "boxes" + (arrows ? " chain" : "")}, values.length ? values.map((value, i) => el("div", {class: "box" + (changed && said(old[i]) !== said(value) ? " changed" : "") + (marks.some(([, at]) => at === i) ? " here" : "") + (i < from || i > to ? " out" : "")},
            el("b", {}, said(value) === "" ? "\" \"" : said(value)), arrows ? null : el("i", {}, String(i)), marks.filter(([, at]) => at === i).map(([name]) => el("u", {}, name))))
            : el("span", {class: "nothing"}, "empty"));
    }

    function grid(rows, old, marks) {
        return el("table", {class: "grid"}, rows.map((row, r) => el("tr", {}, (Array.isArray(row) ? row : [row]).map((value, c) => el("td", {
            class: [Array.isArray(old?.[r]) && old[r].length === row.length && said(old[r][c]) !== said(value) ? "changed" : "", marks.some(([y, x]) => y === r && (x === c || x === undefined)) ? "here" : ""].join(" ")}, said(value))))));
    }

    /** values go row by row from the top, null is a missing child. */
    function tree(values, now, done) {
        if (!values.length) return el("span", {class: "nothing"}, "empty");
        const root = {value: values[0], level: 0}, line = [root];
        for (let i = 1, k = 0; i < values.length && k < line.length; k++) for (const side of ["left", "right"]) {
            if (i < values.length && values[i] !== null) line.push(line[k][side] = {value: values[i], level: line[k].level + 1, parent: line[k]});
            i++;
        }
        let x = 0;
        const place = node => { if (!node) return; place(node.left); node.x = 24 + 44 * x++; place(node.right); };
        place(root);
        const y = node => 24 + node.level * 62;
        return picture(44 * x + 4, 62 * Math.max(...line.map(n => n.level)) + 48, "tree", [
            ...line.filter(n => n.parent).map(n => svg("line", {x1: n.parent.x, y1: y(n.parent), x2: n.x, y2: y(n)})),
            ...line.map(n => circle(n.x, y(n), n.value, n.value === now ? "now" : done.has(said(n.value)) ? "done" : ""))]);
    }

    function graph(pairs, now, done) {
        const names = [...new Map(pairs.flatMap(([from, to]) => [from, ...ends(to).map(([name]) => name)]).map(n => [said(n), n])).values()];
        const size = Math.max(210, names.length * 44), middle = size / 2;
        const at = new Map(names.map((name, i) => [said(name), [middle + (middle - 26) * Math.sin(2 * Math.PI * i / names.length), middle - (middle - 26) * Math.cos(2 * Math.PI * i / names.length)]]));
        const lines = [];
        for (const [from, to] of pairs) for (const [name, weight] of ends(to)) {
            const [x1, y1] = at.get(said(from)), [x2, y2] = at.get(said(name));
            lines.push(svg("line", {x1, y1, x2, y2}));
            if (weight !== undefined) lines.push(svg("text", {x: (x1 * 1.15 + x2) / 2.15, y: (y1 * 1.15 + y2) / 2.15 - 5, class: "weight"}, said(weight)));
        }
        return picture(size, size, "graph", [...lines, ...names.map(name => circle(...at.get(said(name)), name, said(name) === now ? "now" : done.has(said(name)) ? "done" : ""))]);
    }
    /** Neighbours can be [b, c], [[b, 4], [c, 2]] or {b: 4}. */
    const ends = to => to?.$d || (Array.isArray(to) ? to : to?.$s || []).map(n => Array.isArray(n) ? n : [n]);

    /** A dictionary inside a dictionary is a tree of letters. "*" marks the end of a word. */
    const isLetters = value => value?.$d?.some(([, v]) => v?.$d) && value.$d.every(([, v]) => v?.$d || v === true);
    function letters(top, here) {
        const wanted = JSON.stringify(here), nodes = [], lines = [];
        let column = 0, found = false;
        const place = (value, name, level) => {
            const node = {name, level, end: value.$d.some(([key]) => key === "*"), now: !found && JSON.stringify(value) === wanted};
            found ||= node.now;
            nodes.push(node);
            const below = value.$d.filter(([, v]) => v?.$d).map(([key, v]) => place(v, key, level + 1));
            node.x = below.length ? (below[0].x + below.at(-1).x) / 2 : 26 + 56 * column++;
            below.forEach(child => lines.push(svg("line", {x1: node.x, y1: 24 + level * 58, x2: child.x, y2: 24 + child.level * 58})));
            return node;
        };
        place(top, "", 0);
        return picture(56 * column, 58 * Math.max(...nodes.map(n => n.level)) + 48, "tree",
            [...lines, ...nodes.map(n => circle(n.x, 24 + n.level * 58, n.name, n.now ? "now" : n.end ? "done" : ""))]);
    }

    function draw(value, {old, marks = [], now, done = new Set(), isGraph, here} = {}) {
        if (value?.$t) return tree(value.$t, now, done);
        if (value?.$c) return boxes(value.$c, old?.$c, marks, true);
        if (!isGraph && isLetters(value)) return letters(value, here);
        if (value?.$d) return isGraph ? graph(value.$d, now, done) : value.$d.length ? el("div", {class: "pairs"}, value.$d.map(([key, v]) =>
            el("div", {class: "pair" + (old?.$d && said(old.$d.find(([k]) => said(k) === said(key))?.[1] ?? null) !== said(v) ? " changed" : "")}, el("b", {}, said(key)), el("span", {}, said(v))))) : el("span", {class: "nothing"}, "empty");
        if (value?.$s) return boxes(value.$s, null, [], true);
        if (Array.isArray(value)) return value.length && value.every(Array.isArray) ? grid(value, old, marks) : boxes(value, old, marks);
        if (typeof value === "string" && value.length < 24) return boxes([...value], typeof old === "string" ? [...old] : null, marks);
        return el("span", {class: "one"}, said(value));
    }

    /* ---------- the moving picture of a topic ---------- */

    /** Back, next, play and the slider. render(i) draws step i. */
    function player(last, render) {
        const slider = $("#demoAt"), play = $("#demoPlay");
        let at = 0, timer;
        slider.max = last;
        function stop() { clearInterval(timer); timer = 0; play.textContent = "Play"; }
        function show(to) {
            at = Math.max(0, Math.min(last, to));
            slider.value = at;
            render(at);
            $("#demoBack").disabled = at === 0;
            $("#demoNext").disabled = at === last;
            if (at === last) stop();
        }
        play.addEventListener("click", () => {
            if (timer) return stop();
            if (at === last) show(0);
            timer = setInterval(() => show(at + 1), 1700);
            play.textContent = "Pause";
        });
        $("#demoBack").addEventListener("click", () => { stop(); show(at - 1); });
        $("#demoNext").addEventListener("click", () => { stop(); show(at + 1); });
        slider.addEventListener("input", () => { stop(); show(Number(slider.value)); });
        show(0);
    }

    function demo(view) {
        const stage = $("#stage"), lines = $$("#demo .line"), words = $$("#demoWords li").map(li => [...li.childNodes].map(n => n.cloneNode(true)));
        const isSql = course === "sql", last = view.steps.length - (isSql ? 1 : 2);
        const shown = name => /^(java|javascript)$/.test(course) ? name.replace(/_(\w)/g, (_, letter) => letter.toUpperCase()) : name;
        stage.setAttribute("translate", "no");

        /* Step i shows the line that runs, and the values right after it. In SQL every step is a whole query with its result. */
        player(last, at => {
            const line = isSql ? at : view.steps[at][0];
            lines.forEach((node, i) => { node.classList.toggle("now", i === line); if (isSql) node.hidden = i !== line; });
            $("#demoSay").replaceChildren(el("strong", {}, `Step ${at + 1} of ${last + 1}`), " ", el("span", {}, (words[line] || []).map(n => n.cloneNode(true))));
            stage.replaceChildren(...(isSql ? [table(view.steps[at], view.steps[at - 1])] : values(at)));
            stage.style.minHeight = Math.max(stage.offsetHeight, parseFloat(stage.style.minHeight) || 0) + "px";
            const box = lines[line]?.parentElement;
            if (box && box.scrollHeight > box.clientHeight) box.scrollTop = lines[line].offsetTop - box.clientHeight / 2;
        });

        function values(at) {
            const before = view.steps[at][1], [, now, calls, length] = view.steps[at + 1];
            const drawn = new Set(view.draw);
            const nowValue = now[view.now];
            const here = nowValue == null ? undefined : nowValue.$t ? nowValue.$t[0] : nowValue;
            const doneValue = now[view.done];
            const done = new Set((doneValue?.$s || (Array.isArray(doneValue) ? doneValue : doneValue?.$d?.map(([k]) => k)) || []).map(said));
            const isTree = view.draw.some(name => now[name]?.$t);
            const rows = view.draw.filter(name => now[name] !== undefined && now[name] !== null).map(name => {
                const marks = (view.marks[name] || []).map(mark => Array.isArray(mark) ? mark.map(m => now[m]) : [mark, now[mark]])
                    .filter(mark => typeof mark[Array.isArray((view.marks[name] || [])[0]) ? 0 : 1] === "number");
                return el("div", {class: "drawn"}, el("h3", {}, shown(name)), draw(now[name], {old: before[name], marks, now: isTree ? here : said(here ?? null), done, isGraph: name === view.graph, here: now.node}));
            });
            const rest = Object.entries(now).filter(([name, value]) => !drawn.has(name) && !isLetters(value));
            return [...rows,
                calls.length ? el("div", {class: "calls"}, el("h3", {translate: "yes"}, "Waiting calls"), calls.map(call => el("span", {}, call))) : "",
                rest.length ? el("div", {class: "small-values"}, rest.map(([name, value]) => el("span", {class: said(before[name] ?? "") !== said(value) || !(name in before) ? "changed" : ""}, el("b", {}, shown(name)), " = ", said(value)))) : "",
                view.printed ? el("div", {class: "screen"}, el("h3", {translate: "yes"}, "On the screen"), el("pre", {}, view.printed.slice(0, length) || " ")) : ""];
        }
    }

    /** The result of a query. Columns that were not there one step before are marked. */
    function table(result, before) {
        return result.columns.length ? el("table", {class: "result"}, el("thead", {}, el("tr", {}, result.columns.map(name => el("th", {class: before && !before.columns.includes(name) ? "changed" : ""}, name)))),
            el("tbody", {}, result.rows.map(row => el("tr", {}, row.map(value => el("td", {}, value === null ? "NULL" : String(value))))))) : el("span", {class: "nothing", translate: "yes"}, "No rows");
    }
    if ($("#view")) demo(JSON.parse($("#view").textContent));

    /* ---------- code in two languages ---------- */

    $$("[data-tab]").forEach(tab => tab.addEventListener("click", () => {
        const box = tab.parentElement.parentElement;
        $$("[data-tab]", box).forEach(other => other.setAttribute("aria-selected", other === tab));
        $$("[data-code]", box).forEach(block => block.hidden = block.dataset.code !== tab.dataset.tab);
    }));
    if (course === "dsa" && saved.lang === "java") $$("[data-tab=java]").forEach(tab => tab.click());

    // Under every piece of code: what does each line do?
    $$("[data-code]").forEach(block => {
        const place = el("div", {}), button = C2JHelper.linesButton(() => block.textContent, () => block.dataset.code, place);
        const both = el("div", {class: "lines-box", hidden: block.hidden}, button, place);
        block.after(both);
        new MutationObserver(() => both.hidden = block.hidden).observe(block, {attributeFilter: ["hidden"]});
    });

    /* ---------- finding topics and problems ---------- */

    const dots = $$(".dots [data-problem]"), solved = dots.filter(dot => saved.done.includes(dot.dataset.problem)).length;
    if (solved) {
        const next = dots.find(dot => !saved.done.includes(dot.dataset.problem));
        $("#topicNext").replaceChildren(el("span", {}, `You have solved ${solved} of ${dots.length} problems.`), " ",
            next ? el("a", {class: "button small", href: base + next.dataset.problem}, "Solve the next one") : "");
    }

    /* The hopscotch: a square fills up with chalk while you solve the 15 problems of its topic. */
    $$("[data-hop]").forEach(square => square.style.setProperty("--done", saved.done.filter(id => id.startsWith(square.dataset.hop + "/")).length / 15));

    const find = $("#dsaText");
    if (find) {
        let level = "", list;
        const plain = text => text.toLowerCase().normalize("NFKC");
        async function show() {
            const asked = plain(find.value).split(/[^\p{L}\p{M}\p{N}+#]+/u).filter(word => word && word !== "dsa");
            const searching = Boolean(asked.length || level);
            $("#dsaTopics").hidden = searching;
            $("#dsaFound").hidden = !searching;
            if (!searching) return;
            list ||= fetch(link("/search.json")).then(r => r.json()).then(all => all.filter(([, path]) => path.startsWith("/dsa/"))).catch(() => { list = null; return []; });
            const names = Object.fromEntries($$("[data-topic]", $("#dsaTopics")).map(a => [a.dataset.topic, $("strong", a).textContent]));
            const hits = (await list).map(([title, path, , words]) => {
                const all = plain(title + " " + words + " " + path);
                const name = plain(title);
                return {title, path, words, score: asked.every(word => all.includes(word)) ? asked.reduce((sum, word) => sum + (name.includes(word) ? 3 : 1), path.split("/").length === 3 ? 2 : 0) : -1};
            }).filter(hit => hit.score >= 0 && (!level || new RegExp(`(^| )${level} `).test(hit.words) && hit.path.split("/").length === 4)).sort((a, b) => b.score - a.score);
            $("#dsaFound").replaceChildren(...hits.slice(0, level && !asked.length ? 150 : 40).map(hit => {
                const [, , topic, problem] = hit.path.split("/");
                return el("li", {}, el("a", {href: hit.path, class: saved.done.includes(topic + "/" + problem) ? "done" : ""}, el("strong", {}, hit.title), el("span", {}, problem ? names[topic] : "Topic")));
            }), hits.length ? "" : el("li", {}, "Nothing found. Try one shorter word, such as \"tree\"."));
        }
        find.addEventListener("input", show);
        $$("#dsaFind [data-level]").forEach(button => button.addEventListener("click", () => {
            level = button.dataset.level;
            $$("#dsaFind [data-level]").forEach(other => other.setAttribute("aria-pressed", other === button));
            show();
        }));
    }

    /* ---------- questions: our own answers first, then the AI, then the closest answers ---------- */

    const ask = $("#topicAsk"), explainIn = $("#explainIn");
    let about = () => ({});
    if (ask) {
        const topic = $("main").dataset.topic, path = (base + (course === "dsa" ? "" : course + "/") + topic).slice(1);
        const problem = $(".error", ask), answers = $("#topicAnswers");
        if (explainIn) {
            if (saved.explainIn) explainIn.value = saved.explainIn;
            explainIn.addEventListener("change", () => { saved.explainIn = explainIn.value; save(); });
        }
        ask.addEventListener("submit", event => {
            event.preventDefault();
            const field = $("#topicQuestion"), question = field.value.trim();
            if (!question) { field.focus(); return; }
            busy($("button[type=submit]", ask), "Thinking", problem, async () => {
                answers.prepend(await C2JHelper.answer(question, path, () => post("/api/topic/help", {help: "question", course, topic, question, explainIn: explainIn?.value, ...about()})));
                field.value = "";
            });
        });
        $("#topicExplain")?.addEventListener("click", event => busy(event.currentTarget, "Thinking", problem, async () =>
            answers.prepend(C2JHelper.says(await postOnce("/api/topic/explain", {course, topic, problem: about().problem, explainIn: explainIn?.value})))));
    }

    return {saved, save, draw, table, explainIn: () => explainIn?.value, sendWith: fn => about = fn};
})();
