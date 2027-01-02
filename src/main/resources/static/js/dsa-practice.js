/* One DSA problem: write the function, check it, get hints. */
(() => {
    const {$, $$, el, t, rich, post, busy, openInTutor} = C2J;
    const {saved, save, draw, explainIn, sendWith} = C2JTopic;
    const {look, linesButton, says} = C2JHelper;

    const p = JSON.parse($("#data").textContent);
    const files = {...$("#problem").dataset};
    const id = `${p.topic}/${p.slug}`;
    const lang = $("#lang"), code = $("#code"), output = $("#output"), nextStep = $("#nextStep"), error = $("#error");
    const NODES = {list: "$c", tree: "$t"};
    const hints = $$("#hints li");
    let lastOutput = "", misses = 0;

    const key = () => `${id}/${saved.lang}`;
    const starter = () => C2JCode.starter(saved.lang, p);
    const started = () => code.value.trim() !== starter().trim();
    const guide = (text, label, action) => nextStep.replaceChildren(...[text].flat(), label ? typeof action === "string" ? el("a", {class: "button small", href: action}, label)
        : el("button", {class: "button small", type: "button", onclick: action}, label) : "");

    const {draw: drawGutter} = C2JCoder.editor(code, $(".gutter"), () => {
        if (started()) saved.code[key()] = code.value; else delete saved.code[key()];
        save();
    }, () => $("#check").click());

    function open(language) {
        saved.lang = language;
        save();
        lang.value = language;
        code.value = saved.code[key()] ?? starter();
        $("#watch").hidden = language !== "python" || p.params.some(([, type]) => NODES[type]) || NODES[p.returns];
        $("#where").textContent = files[language] ? "This runs in your own browser. Your code is not sent anywhere."
            : "This language runs on Wandbox, a free public compiler. Don't put passwords or private code in it.";
        drawGutter();
    }
    lang.addEventListener("change", () => open(lang.value));
    open([...lang.options].some(o => o.value === saved.lang) ? saved.lang : "python");

    const nodesIn = p.params.map(([name, type], i) => NODES[type] ? [name, {[NODES[type]]: p.tests[0][0][i]}] : null).filter(Boolean);
    $("#exampleDrawing").setAttribute("translate", "no");
    $("#exampleDrawing").append(...nodesIn.map(([, value]) => draw(value)));

    const isDone = () => saved.done.includes(id);
    $("#solved").hidden = !isDone();
    if (isDone()) guide("You have solved this one. Can you do it again from memory?");
    else guide("Read the story and the example. Say in your own words what to do. Then write the function.");

    /* ---------- checking ---------- */

    const names = p.params.map(([name]) => name);
    const show = value => JSON.stringify(value);

    function testRow(result, i) {
        const [args] = p.tests[i];
        return el("details", {class: "test " + (result.ok ? "good" : "bad")}, el("summary", {}, el("span", {}, `Test ${i + 1}`), " ", el("span", {}, result.ok ? "Right" : "Not yet")),
            el("table", {translate: "no"}, names.map((name, k) => el("tr", {}, el("th", {}, name), el("td", {}, show(args[k])))),
                el("tr", {}, el("th", {translate: "yes"}, "Right answer"), el("td", {}, result.want)),
                result.ok ? null : el("tr", {class: "wrong"}, el("th", {translate: "yes"}, "Your answer"), el("td", {}, result.error || (result.got === "null" ? el("span", {translate: "yes"}, "nothing") : result.got) || el("span", {translate: "yes"}, "nothing")))));
    }

    const help = kind => post("/api/topic/help", {help: kind, topic: p.topic, problem: p.slug, language: saved.lang, code: code.value, output: lastOutput, explainIn: explainIn()});
    function askAboutError() {
        const problem = el("p", {class: "error", role: "alert"}), answer = el("div", {});
        const button = el("button", {class: "button quiet small", type: "button"}, "Explain this error in my language");
        button.addEventListener("click", () => busy(button, "Reading it", problem, async () => answer.replaceChildren(says(await help("error")))));
        return el("div", {class: "stack"}, button, problem, answer);
    }

    /** What most often goes wrong, in plain words. */
    function reason(first, text) {
        if (!new RegExp(`\\b${p.fn}\\b`).test(code.value)) return `Keep the name of the function. It must be called ${p.fn}.`;
        if (first?.got === "null" && p.returns !== "list" && p.returns !== "tree") return "Your function gave back nothing. Did you print the answer? Use return, so that we can read it.";
        const seen = text && look(code.value, saved.lang)[0];
        return seen ? `Line ${seen[0]}: ${t(seen[1])}` : C2JCoder.explain(text);
    }

    $("#check").addEventListener("click", () => busy($("#check"), "Checking", error, async () => {
        if (!started()) { guide("The function is still empty. Write your idea first, even if it's slow or wrong."); code.focus(); return; }
        const waiting = text => output.replaceChildren(el("p", {}, text));
        waiting("Checking your answer.");
        const run = await C2JRun.run(saved.lang, C2JCode.program(saved.lang, p, code.value), "", files, waiting).catch(problem => { waiting("The check did not finish."); throw problem; });
        const {results, printed} = C2JCode.read(run.output, p.tests);
        const right = results.filter(r => r.ok).length, first = results.find(r => !r.ok);
        const broken = !results.some(r => r.ran);
        const errorText = broken ? run.error : first?.error || (first && !first.ran ? run.error : "");
        const why = first && reason(first, errorText || "");
        lastOutput = (broken ? run.error : first ? `Input ${show(p.tests[results.indexOf(first)][0])}, expected ${first.want}, got ${first.error || first.got || run.error}` : "All tests passed.").slice(0, 2500);

        const rows = broken ? [] : results.map(testRow);
        if (first && !broken) rows[results.indexOf(first)].open = true;
        output.replaceChildren(...[
            broken ? el("pre", {class: "bad"}, run.error.slice(0, 1500)) : el("p", {class: "tests-count"}, el("strong", {}, `${right} of ${results.length} tests are right.`)),
            why ? el("p", {class: "said"}, why) : null, ...rows,
            printed ? el("div", {}, el("p", {}, "Your code printed:"), el("pre", {}, printed.slice(0, 3000))) : null,
            errorText && C2J.ai ? askAboutError() : null].filter(Boolean));

        if (!first) {
            if (!isDone()) { saved.done.push(id); save(); }
            $("#solved").hidden = false;
            const next = $("#nextProblem")?.getAttribute("href");
            guide("All tests are right! Now open the answer and compare: is theirs shorter or faster? Say in one sentence why yours works.", next ? "Next problem" : "", next);
            return;
        }
        misses++;
        if (broken || errorText) guide("An error is normal, everybody gets them all day. Read the yellow note, fix one thing, and check again.");
        else if (misses < 2) guide("Close. Take the first wrong test and go through your code by hand with it.");
        else guide("Take a hint. Needing one is part of learning.", "Give me a hint", () => $("#hint").click());
    }));

    /* ---------- hints: three of ours, then the AI looks at the code ---------- */

    $("#hint").addEventListener("click", () => {
        const next = hints.find(li => li.hidden);
        if (next) {
            next.hidden = false;
            guide(["Hint: ", el("span", {}, [...next.childNodes].map(n => n.cloneNode(true)))]);
            return;
        }
        const seen = look(code.value, saved.lang)[0];
        if (seen || !C2J.ai) return guide(seen ? `Line ${seen[0]}: ${t(seen[1])}` : "You have seen all hints. Open the plan in words and write one step at a time.");
        busy($("#hint"), "Looking at your code", error, async () => {
            const reply = await help("hint");
            guide([...rich(reply.answer), " ", ...rich(reply.next)]);
        });
    });

    $("#watch").addEventListener("click", () => openInTutor("python", `${code.value.trimEnd()}\n\nprint(${p.fn}(${p.tests[0][0].map(python).join(", ")}))\n`));
    const python = value => Array.isArray(value) ? `[${value.map(python).join(", ")}]` : value === null ? "None" : value === true ? "True" : value === false ? "False" : JSON.stringify(value);

    $("#reset").addEventListener("click", () => {
        if (started() && !confirm(t("Clear your code for this lesson?"))) return;
        delete saved.code[key()];
        save();
        open(saved.lang);
    });

    $("#lines").append(linesButton(() => code.value, () => saved.lang, $("#linesBox")));
    sendWith(() => ({problem: p.slug, language: saved.lang, code: started() ? code.value : "", output: lastOutput}));
})();
