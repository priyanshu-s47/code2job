/* One problem of a language course: write the program, check it, and hear what went wrong without any AI. */
(() => {
    const {$, $$, el, t, rich, post, busy, openInTutor} = C2J;
    const {saved, save, table, explainIn, sendWith} = C2JTopic;
    const {look, differ, differRows, slip, linesButton, says} = C2JHelper;

    const p = JSON.parse($("#data").textContent), lang = p.course, isSql = lang === "sql";
    const files = {...$("#problem").dataset}, here = Boolean(files[lang]);
    const id = `${lang}/${p.topic}/${p.slug}`;
    const code = $("#code"), input = $("#input"), output = $("#output"), nextStep = $("#nextStep"), error = $("#error");
    const hints = $$("#hints li");
    // Other languages ask the free compiler once for every test, so they get the first three.
    const tests = here || C2JCourse.wrapped(lang) ? p.tests : p.tests.slice(0, 3);
    let lastOutput = "", misses = 0;

    const started = () => Boolean(code.value.trim()) && code.value.trim() !== p.start.trim();
    const guide = (text, label, action) => nextStep.replaceChildren(...[text].flat(), label ? typeof action === "string" ? el("a", {class: "button small", href: action}, label)
        : el("button", {class: "button small", type: "button", onclick: action}, label) : "");
    const waiting = text => output.replaceChildren(el("p", {}, text));

    const {draw} = C2JCoder.editor(code, $(".gutter"), () => {
        if (started()) saved.code[id] = code.value; else delete saved.code[id];
        save();
    }, () => $("#check").click());
    code.value = saved.code[id] ?? p.start;
    draw();

    const isDone = () => saved.done.includes(id);
    $("#solved").hidden = !isDone();
    guide(isDone() ? "You have solved this one. Can you do it again from memory?" : "Read the story and the example. Say in your own words what to do. Then write the code.");

    /* ---------- running ---------- */

    const sql = text => `${text.trimEnd().replace(/;$/, "")}\n;\n${p.after}`;
    const rowsOf = run => run.tables?.at(-1)?.rows || [];
    const inOrder = rows => JSON.stringify(p.ordered ? rows : rows.map(row => JSON.stringify(row)).sort());

    /** One result for every test: {input, want, got, error, ran, ok}. */
    async function runAll() {
        if (isSql) {
            const all = [];
            for (const [i, want] of tests.entries()) {
                const run = await C2JRun.run("sql", sql(code.value), p.shops.setup[i], files, waiting), rows = rowsOf(run);
                all.push({input: "", want, got: rows, table: run.tables?.at(-1), error: run.error, ran: run.ok, ok: run.ok && inOrder(rows) === inOrder(want)});
            }
            return all;
        }
        if (C2JCourse.wrapped(lang)) {
            const run = await C2JRun.run(lang, C2JCourse.wrap(lang, code.value, tests), "", files, waiting);
            const all = C2JCourse.read(run.output, tests);
            if (!all.some(r => r.ran)) all[0].error = run.error || "It ran without an error, but printed nothing.";
            return all;
        }
        const all = [];
        const one = async ([given, want]) => {
            const run = await C2JRun.run(lang, code.value, given + (here ? "" : "\n"), files, waiting);
            return {input: given, want: C2JCourse.clean(want), got: run.output, error: run.ok ? "" : run.error, ran: run.ok || Boolean(run.output)};
        };
        for (const test of tests) {
            all.push(await one(test));
            if (all[0].error) break; // The other tests would say the same.
            // A slow compiler gets the rest at the same time, so nobody waits three times.
            if (!here) { all.push(...await Promise.all(tests.slice(1).map(one))); break; }
        }
        return C2JCourse.judge(all);
    }

    /* ---------- what went wrong, in plain words ---------- */

    function reason(results, first) {
        if (results.every(r => r.ran && !r.error)) {
            const same = outputs => isSql ? outputs.map(inOrder) : outputs;
            const known = slip(p.slips.map(([say, wrong]) => [say, same(isSql ? wrong : wrong.slice(0, tests.length))]), same(results.map(r => r.got)));
            if (known) return rich(known);
        }
        const seen = look(code.value, lang)[0];
        if (first.error) {
            const said = C2JCoder.explain(first.error);
            return seen ? [el("strong", {}, `Line ${seen[0]}:`), " ", el("span", {}, seen[1])] 
                : said || (first.error.length < 200 ? first.error : null);
        }
        const said = isSql ? differRows(first.got, first.want, p.ordered) : differ(results);
        return said || (seen ? [el("strong", {}, `Line ${seen[0]}:`), " ", el("span", {}, seen[1])] : null);
    }

    function testRow(r, i) {
        const row = (name, value, wrong) => el("tr", {class: wrong ? "wrong" : ""}, el("th", {}, name), el("td", {}, value instanceof Node ? value : value ? el("pre", {}, value) : el("span", {}, "nothing")));
        const columns = r.table?.columns || [];
        return el("details", {class: "test " + (r.ok ? "good" : "bad")}, el("summary", {}, el("span", {}, isSql ? (i ? "Second shop, other data" : "Our shop") : `Test ${i + 1}`), " ", el("span", {}, r.ok ? "Right" : "Not yet")),
            el("table", {class: "outputs"}, r.input ? row("Input", r.input) : null,
                row("Right answer", isSql ? table({columns: columns.length === r.want[0]?.length ? columns : (r.want[0] || []).map((_, k) => String(k + 1)), rows: r.want}) : r.want),
                r.ok ? null : row("Your answer", r.error || (isSql ? r.table ? table(r.table) : "" : r.got), true)));
    }

    const help = kind => post("/api/topic/help", {help: kind, course: lang, topic: p.topic, problem: p.slug, language: lang, code: code.value, output: lastOutput, explainIn: explainIn()});
    function askAboutError() {
        const problem = el("p", {class: "error", role: "alert"}), answer = el("div", {});
        const button = el("button", {class: "button quiet small", type: "button"}, "Explain this error in my language");
        button.addEventListener("click", () => busy(button, "Reading it", problem, async () => answer.replaceChildren(says(await help("error")))));
        return el("div", {class: "stack"}, button, problem, answer);
    }

    $("#check").addEventListener("click", () => busy($("#check"), "Checking", error, async () => {
        if (!started()) { guide("The program is still empty. Write your idea first, even if it's slow or wrong."); code.focus(); return; }
        waiting("Checking your answer.");
        const results = await runAll().catch(problem => { waiting("The check did not finish."); throw problem; });
        const right = results.filter(r => r.ok).length, first = results.find(r => !r.ok);
        const broken = !results.some(r => r.ran);
        const why = first && reason(results, first);
        lastOutput = !first ? "All tests passed." : `Input ${first.input}, expected ${JSON.stringify(first.want)}, got ${first.error || JSON.stringify(first.got)}`.slice(0, 2500);

        const rows = broken ? [] : results.map(testRow);
        if (first && !broken) rows[results.indexOf(first)].open = true;
        output.replaceChildren(...[
            broken ? el("pre", {class: "bad"}, first.error.slice(0, 1500)) : el("p", {class: "tests-count"}, el("strong", {}, `${right} of ${results.length} tests are right.`)),
            why ? el("p", {class: "said"}, why) : null, ...rows,
            first?.error && C2J.ai ? askAboutError() : null].filter(Boolean));

        if (!first) {
            if (!isDone()) { saved.done.push(id); save(); }
            $("#solved").hidden = false;
            const next = $("#nextProblem")?.getAttribute("href");
            guide("All tests are right! Now open the answer and compare: is theirs shorter or clearer? Say in one sentence why yours works.", next ? "Next problem" : "", next);
            return;
        }
        misses++;
        if (broken || first.error) guide("An error is normal, everybody gets them all day. Read the yellow note, fix one thing, and check again.");
        else if (misses < 2) guide("Close. Read the yellow note, then go through your code by hand with the first wrong test.");
        else guide("Take a hint. Needing one is part of learning.", "Give me a hint", () => $("#hint").click());
    }));

    $("#run").addEventListener("click", () => busy($("#run"), "Running", error, async () => {
        waiting("Running your code.");
        const run = await C2JRun.run(lang, isSql ? sql(code.value) : code.value, isSql ? p.shops.setup[0] : input.value + (here ? "" : "\n"), files, waiting).catch(problem => { waiting("Nothing ran."); throw problem; });
        const said = run.error && C2JCoder.explain(run.error);
        output.replaceChildren(...[isSql ? run.ok && table(run.tables?.at(-1) || {columns: [], rows: []}) : run.output && el("pre", {}, run.output),
            run.error ? el("pre", {class: run.ok ? "" : "bad"}, run.error) : null, said ? el("p", {class: "said"}, said) : null,
            run.ok && !run.output && !run.error && !isSql ? el("p", {}, "It ran without an error, but printed nothing.") : null].filter(Boolean));
    }));

    /* ---------- hints: three of ours, then a look at the code ---------- */

    $("#hint").addEventListener("click", () => {
        const next = hints.find(li => li.hidden);
        if (next) {
            next.hidden = false;
            guide(["Hint: ", el("span", {}, [...next.childNodes].map(n => n.cloneNode(true)))]);
            return;
        }
        const seen = look(code.value, lang)[0];
        if (seen || !C2J.ai) return guide(seen ? [el("strong", {}, `Line ${seen[0]}:`), " ", el("span", {}, seen[1])] : "You have seen all hints. Open the plan in words and write one step at a time.");
        busy($("#hint"), "Looking at your code", error, async () => {
            const reply = await help("hint");
            guide([...rich(reply.answer), " ", ...rich(reply.next)]);
        });
    });

    $("#watch")?.addEventListener("click", () => openInTutor("python", code.value, input.value));
    $("#lines").append(linesButton(() => code.value, () => lang, $("#linesBox")));
    $("#reset").addEventListener("click", () => {
        if (started() && !confirm(t("Clear your code for this lesson?"))) return;
        delete saved.code[id];
        save();
        code.value = p.start;
        draw();
    });
    sendWith(() => ({problem: p.slug, language: lang, code: started() ? code.value : "", output: lastOutput}));
})();
