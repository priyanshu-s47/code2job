(async () => {
    const {$, el, t, post, postOnce, known, busy, store} = C2J;

    const root = $("#tutor");
    const files = {...root.dataset};
    const lang = $("#lang");
    const explainIn = $("#explainIn");
    const code = $("#code");
    const gutter = $(".gutter");
    const input = $("#input");
    const output = $("#output");
    const error = $("#error");
    const nextStep = $("#nextStep");

    const LOCAL = ["python", "javascript", "sql", "html"];
    const FREE_START = {
        html: "<!DOCTYPE html>\n<html>\n<head>\n  <style>\n    body { font-family: sans-serif; padding: 2rem; }\n    h1 { color: darkgreen; }\n  </style>\n</head>\n<body>\n  <h1>My first page</h1>\n  <p>Change this text and press Run.</p>\n</body>\n</html>\n",
        typescript: "const name: string = \"Asha\";\nconsole.log(`Hi ${name}`);\n",
        csharp: "using System;\n\nclass Program\n{\n    static void Main()\n    {\n        Console.WriteLine(\"Hi\");\n    }\n}\n",
        go: "package main\n\nimport \"fmt\"\n\nfunc main() {\n\tfmt.Println(\"Hi\")\n}\n",
        rust: "fn main() {\n    println!(\"Hi\");\n}\n",
        php: "<?php\necho \"Hi\\n\";\n",
        ruby: "puts \"Hi\"\n",
        swift: "print(\"Hi\")\n"
    };

    /* Common beginner errors in plain words. Most visitors never need the AI for these. */
    const ERRORS = [
        [/NameError: name '(\w+)'/, m => `Python doesn't know the name ${m[1]}. Check the spelling, or give it a value before you use it.`],
        [/IndentationError|TabError/, () => "The spaces at the start of a line are off. Lines that belong together need the same number of spaces."],
        [/EOFError|NoSuchElementException/, () => "The program asked for input, but there was none left. Open \"Input for the program\" and add one value per line."],
        [/invalid literal for int\(\)|NumberFormatException|InputMismatchException/, () => "The program tried to turn text into a number, but the text is not a whole number."],
        [/TypeError: can only concatenate str|unsupported operand type/, () => "You mixed text and a number. Turn one of them into the other type first, for example with int() or str()."],
        [/IndexError|ArrayIndexOutOfBounds|IndexOutOfBounds|out_of_range/, () => "You asked for a position that doesn't exist. Counting starts at 0, so the last position is the length minus 1."],
        [/KeyError/, () => "That key is not in the dictionary. Check it first, or use .get(key, 0)."],
        [/ZeroDivisionError|\/ by zero/, () => "Something was divided by zero. Check the number before you divide."],
        [/NullPointerException/, () => "A variable holds nothing (null), and you tried to use it. The message names which one."],
        [/StackOverflowError|RecursionError|Maximum call stack/, () => "A function keeps calling itself and never stops. It needs a case where it just returns."],
        [/ReferenceError: (\S+) is not defined/, m => `JavaScript doesn't know ${m[1]}. Check the spelling, or create it with let or const first.`],
        [/Assignment to constant/, () => "You tried to change a const. Use let for values that change."],
        [/is not a function/, () => "You used ( ) on something that is not a function. Check the name before the brackets."],
        [/cannot find symbol|was not declared in this scope|undeclared/, () => "The compiler doesn't know one of the names. Check the spelling and capital letters, and declare it before you use it."],
        [/';' expected|expected ';'/, () => "A semicolon is missing. It is usually at the end of the line in the message, or the line above it."],
        [/incompatible types|cannot convert/, () => "The value doesn't match the type of the variable, such as text in an int."],
        [/reached end of file while parsing|expected '\}'|expected declaration or statement at end|Unexpected end of input|was never closed/, () => "A bracket was opened and never closed. Count the { } and ( ) pairs."],
        [/no such column: (\S+)/, m => `There is no column called ${m[1]}. Text values need single quotes, like 'Pune'.`],
        [/no such table: (\S+)/, m => `There is no table called ${m[1]}. Here you have students and payments.`],
        [/SyntaxError|syntax error|error: expected/i, () => "Something is written in a way the language can't read. Look at the line in the message and the one above it: a missing bracket, quote or colon is the usual reason."],
        [/too long|never ends|Stopped/, () => "Check your loop. Does the value in its condition change each time, so that it can end?"]
    ];

    const state = {lang: "python", lesson: {}, done: {}, code: {}, explainIn: "", ...store.get("tutor")};
    const lessons = await fetch(files.lessons).then(r => r.json()).catch(() => []);
    const save = () => store.set("tutor", state);
    const lessonsOf = language => lessons.filter(l => l.example[language]);
    const current = () => lessonsOf(state.lang).find(l => l.id === state.lesson[state.lang]);
    const doneList = () => state.done[state.lang] ||= [];
    const key = () => `${state.lang}/${current()?.id || "free"}`;
    const starter = () => lang.selectedOptions[0].dataset.starter || FREE_START[state.lang] || "";

    let lastOutput = "";
    let misses = 0;

    /* ---------- drawing ---------- */

    function drawGutter() {
        gutter.textContent = Array.from({length: code.value.split("\n").length}, (_, i) => i + 1).join("\n");
        gutter.scrollTop = code.scrollTop;
    }

    /** The mentor's line above the editor: always one clear thing to do. */
    function guide(text, label, action) {
        nextStep.replaceChildren(text, label ? el("button", {class: "button small", type: "button", onclick: action}, label) : "");
    }

    function open(language, lessonId) {
        state.lang = language;
        const list = lessonsOf(language);
        if (lessonId !== undefined) state.lesson[language] = lessonId;
        else if (!state.lesson[language]) state.lesson[language] = list.find(l => !doneList().includes(l.id))?.id || list[0]?.id || "free";
        lang.value = language;
        history.replaceState(null, "", `#${language}${state.lesson[language] === "free" ? "" : "/" + state.lesson[language]}`);
        misses = 0;
        lastOutput = "";
        save();
        draw();
    }

    function draw() {
        const lesson = current();
        const list = lessonsOf(state.lang);

        $("#count").textContent = list.length ? `${doneList().length} of ${list.length} done` : "";
        $(".lesson-menu").hidden = !list.length;
        $("#lessonList").replaceChildren(...list.map(l => el("li", {}, el("button", {type: "button", class: doneList().includes(l.id) ? "done" : "",
                "aria-current": l === lesson ? "true" : null, onclick: () => open(state.lang, l.id)}, l.title, doneList().includes(l.id) ? el("span", {class: "sr"}, " (done)") : null))),
            el("li", {}, el("button", {type: "button", "aria-current": lesson ? null : "true", onclick: () => open(state.lang, "free")}, "Free practice")));

        const box = $("#lesson");
        box.className = lesson ? "lesson" : "lesson free";
        box.replaceChildren(...(lesson ? drawLesson(lesson) : [el("div", {}, el("h2", {}, "Free practice"),
            el("p", {}, state.lang === "sql" ? "Ask your own questions. The tables are students(id, name, city, marks) and payments(id, student_id, amount)." : "Write anything you like and run it."))]));

        code.value = state.code[key()] ?? starter();
        input.value = lesson ? lesson.tests[0][0] : "";
        $("#inputBox").open = Boolean(input.value);
        $("#inputBox").hidden = ["sql", "html"].includes(state.lang);
        $("#check").hidden = $("#hint").hidden = !lesson;
        $("#watch").hidden = state.lang !== "python";
        $("#steps").hidden = true;
        output.replaceChildren(el("p", {}, "Press Run to see what your code does."));
        error.textContent = "";
        $("#answers").replaceChildren();
        $("#where").textContent = LOCAL.includes(state.lang) ? "This runs in your own browser. Your code is not sent anywhere."
            : "This language runs on Wandbox, a free public compiler. Don't put passwords or private code in it.";
        drawGutter();

        if (!lesson) guide("Try an idea of your own. If you get an error, read its last line first.");
        else if (doneList().includes(lesson.id)) guide("You have solved this one. Do it again from memory, or go on.", "Next lesson", goOn);
        else guide("Read the example and guess what it prints. Then do your task in the editor and press Run.");
    }

    function drawLesson(lesson) {
        const example = lesson.example[state.lang];
        const problem = el("p", {class: "error", role: "alert"});
        const more = el("div", {"aria-live": "polite"});
        const explain = el("button", {class: "link", type: "button"}, "Explain it in my language");
        explain.addEventListener("click", () => busy(explain, "Thinking", problem, async () => {
            const reply = await postOnce("/api/tutor/explain", {lesson: lesson.id, language: state.lang, explainIn: explainIn.value});
            more.replaceChildren(tutorSays(reply));
        }));
        const tryIt = el("button", {class: "link", type: "button", onclick: () => {
            if (code.value.trim() !== starter().trim() && !doneList().includes(lesson.id) && !confirm(t("Replace your code with the example?"))) return;
            code.value = example;
            input.value = lesson.input || "";
            $("#inputBox").open = Boolean(lesson.input);
            changed();
            guide("Press Run to see what the example does. Then press \"Start over\" and write your own.");
        }}, "Put the example in the editor");
        return [
            el("div", {}, el("h2", {}, lesson.title), el("p", {}, lesson.idea),
                el("p", {class: "task"}, el("strong", {}, "Your task: "), lesson.task), explain, problem, more),
            el("div", {}, el("pre", {class: "code-block", tabIndex: 0}, example), tryIt)];
    }

    const tutorSays = reply => el("div", {class: "bubble mentor stack"},
        el("p", {class: "text"}, reply.answer),
        reply.example ? el("pre", {class: "code-block", tabIndex: 0}, reply.example) : null,
        reply.next ? el("p", {}, el("strong", {}, "Next: "), reply.next) : null);

    /* ---------- running and checking ---------- */

    const same = text => text.replace(/\r/g, "").split("\n").map(line => line.trimEnd()).join("\n").trim();
    /** Right when the output is the expected one, or ends with it after a question such as "Enter a number: ". */
    function matches(got, want) {
        got = same(got);
        want = same(want);
        return got === want || (got.endsWith(want) && /[\s:?>]$/.test(got.slice(0, -want.length)));
    }

    const runWith = (text, say) => C2JRun.run(state.lang, code.value, LOCAL.includes(state.lang) ? text : text && text + "\n", files, say);
    const waiting = text => output.replaceChildren(el("p", {}, text));
    const explainError = text => { for (const [pattern, say] of ERRORS) { const m = pattern.exec(text); if (m) return say(m); } return ""; };

    function showRun(result) {
        lastOutput = [result.output, result.error].filter(Boolean).join("\n").slice(-2500);
        const help = result.error && explainError(result.error);
        output.replaceChildren(...[
            result.tables?.length ? result.tables.map(t => el("table", {}, el("thead", {}, el("tr", {}, t.columns.map(c => el("th", {}, c)))),
                el("tbody", {}, t.rows.map(row => el("tr", {}, row.map(v => el("td", {}, v === null ? "NULL" : String(v)))))))) : result.output ? el("pre", {}, result.output) : null,
            result.error ? el("pre", {class: result.ok ? "" : "bad"}, result.error) : null,
            help ? el("p", {class: "said"}, help) : null,
            result.ok && !result.output && !result.error && !result.tables?.length ? el("p", {}, "It ran without an error, but printed nothing.") : null,
            !result.ok ? askAboutError() : null
        ].flat().filter(Boolean));
    }

    function askAboutError() {
        const problem = el("p", {class: "error", role: "alert"});
        const answer = el("div", {});
        const button = el("button", {class: "button quiet small", type: "button"}, "Explain this error in my language");
        button.addEventListener("click", () => busy(button, "Reading it", problem, async () => answer.replaceChildren(tutorSays(await help("error")))));
        return el("div", {class: "stack"}, button, problem, answer);
    }

    const help = (kind, question) => post("/api/tutor/help", {help: kind, language: state.lang, task: current()?.task, code: code.value,
        output: lastOutput, question, explainIn: explainIn.value});

    function runPage() {
        const frame = el("iframe", {title: "Your page", src: files.page});
        const send = event => {
            if (event.source !== frame.contentWindow) return;
            removeEventListener("message", send);
            frame.contentWindow.postMessage(code.value, "*");
        };
        addEventListener("message", send);
        output.replaceChildren(frame);
        guide("That's your page. Change a colour or add a line, then run it again.");
    }

    $("#run").addEventListener("click", () => {
        if (state.lang === "html") return runPage();
        busy($("#run"), "Running", error, async () => {
            waiting("Running your code.");
            const result = await runWith(input.value, waiting).catch(problem => { waiting("Nothing ran."); throw problem; });
            showRun(result);
            if (!result.ok) guide("An error is normal, everybody gets them all day. Read the yellow note, fix one thing, and run it again.");
            else if (current() && !doneList().includes(current().id)) guide("It runs. Does it do what the task asks? Then check it.", "Check my answer", () => $("#check").click());
            else guide("It runs. Change one thing and guess the result before you press Run.");
        });
    });

    /* ---------- one step at a time ---------- */

    $("#watch").addEventListener("click", () => busy($("#watch"), "Recording the steps", error, async () => {
        const result = await C2JRun.watch(code.value, input.value, files, waiting);
        output.replaceChildren(result.output ? el("pre", {}, result.output) : el("p", {}, "It printed nothing."));
        if (!result.steps?.length) { showRun(result); return; }
        const steps = result.steps;
        const lines = code.value.split("\n").map((text, i) => el("span", {class: "line"}, el("i", {}, String(i + 1)), text || " "));
        const where = el("p", {class: "watch-where", role: "status"});
        const vars = el("table", {});
        const printed = el("pre", {class: "printed"});
        const slider = el("input", {type: "range", min: 0, max: steps.length - 1, value: 0, "aria-label": "Step"});
        const back = el("button", {class: "button quiet small", type: "button"}, "Back");
        const ahead = el("button", {class: "button small", type: "button"}, "Next step");
        let at = 0;
        const show = to => {
            at = Math.max(0, Math.min(steps.length - 1, to));
            slider.value = at;
            const [line, event, name, values, length] = steps[at];
            const before = steps[at - 1]?.[2] === name ? steps[at - 1][3] : {};
            lines.forEach((node, i) => node.classList.toggle("now", i === line - 1));
            where.replaceChildren(el("strong", {}, `Step ${at + 1} of ${steps.length}`), " ",
                el("span", {}, event === "return" ? (name ? `${name} is finished and goes back.` : "The program is finished.") : `Line ${line} runs next.`));
            vars.replaceChildren(...Object.entries(values).map(([key, value]) => el("tr", {class: before[key] !== value ? "changed" : ""}, el("th", {translate: "no"}, key), el("td", {translate: "no"}, value))));
            printed.textContent = result.output.slice(0, length) || " ";
            back.disabled = at === 0;
            ahead.disabled = at === steps.length - 1;
            const box = lines[line - 1]?.parentElement;
            if (box) box.scrollTop = lines[line - 1].offsetTop - box.clientHeight / 2;
        };
        slider.addEventListener("input", () => show(Number(slider.value)));
        back.addEventListener("click", () => show(at - 1));
        ahead.addEventListener("click", () => show(at + 1));
        $("#steps").replaceChildren(
            el("div", {class: "watch-bar"}, back, ahead, slider), where,
            el("div", {class: "watch-view"}, el("pre", {class: "code-block"}, lines),
                el("div", {class: "stack"}, el("h3", {}, "Variables now"), vars, el("h3", {}, "Printed so far"), printed)),
            result.error ? el("p", {class: "said"}, result.error) : "");
        $("#steps").hidden = false;
        show(0);
        guide("Press Next step and watch the yellow line. Before each press, guess which value will change.");
    }));

    $("#check").addEventListener("click", () => busy($("#check"), "Checking", error, async () => {
        const lesson = current();
        waiting("Checking your answer.");
        const results = [];
        try {
            if (LOCAL.includes(state.lang)) for (const [text] of lesson.tests) results.push(await runWith(text, waiting));
            else results.push(...await Promise.all(lesson.tests.map(([text]) => runWith(text, waiting))));
        } catch (problem) { waiting("The check did not finish."); throw problem; }

        const wrong = results.findIndex((r, i) => !r.ok || !matches(r.output, lesson.tests[i][1]));
        if (wrong < 0) {
            if (!doneList().includes(lesson.id)) doneList().push(lesson.id);
            save();
            const answer = results[0].output;
            draw();
            output.replaceChildren(el("pre", {}, answer), el("p", {class: "said"}, "Correct."));
            const left = lessonsOf(state.lang).filter(l => !doneList().includes(l.id));
            if (left.length) guide("Right! Say in one sentence why it works. Then go on.", "Next lesson", goOn);
            else finished();
            return;
        }
        misses++;
        const [given, want] = lesson.tests[wrong];
        showRun(results[wrong]);
        if (results[wrong].ok) {
            output.replaceChildren(
                given ? el("p", {}, "With this input: ", el("strong", {}, given.split("\n").join(", "))) : "",
                el("div", {class: "compare"}, el("div", {}, el("strong", {}, "Expected"), el("pre", {}, want)),
                    el("div", {}, el("strong", {}, "Your program printed"), el("pre", {}, results[wrong].output || "nothing"))));
            guide(misses < 2 ? "Close. Compare the two boxes letter by letter, then change one thing."
                : "Take a hint. Needing one is part of learning.", misses < 2 ? "" : "Give me a hint", () => $("#hint").click());
        } else guide("The program stopped with an error. Read the yellow note and fix that line first.");
    }));

    function goOn() {
        const list = lessonsOf(state.lang);
        const at = list.indexOf(current());
        const next = [...list.slice(at + 1), ...list.slice(0, at + 1)].find(l => !doneList().includes(l.id)) || list[at + 1];
        if (!next) return finished();
        open(state.lang, next.id);
        $("#lesson").scrollIntoView({block: "start"});
    }

    function finished() {
        nextStep.replaceChildren(`You finished all ${lang.selectedOptions[0].text} lessons. Now build something of your own, because that's what you can show an employer.`,
            el("a", {class: "button small", href: "/roadmap"}, "Plan my next weeks"));
    }

    let hintsShown = {};
    $("#hint").addEventListener("click", () => {
        const lesson = current();
        const shown = hintsShown[lesson.id] || 0;
        if (shown < lesson.hints.length) {
            hintsShown[lesson.id] = shown + 1;
            guide(`Hint: ${lesson.hints[shown]}`);
            return;
        }
        // Our own hints are used up. Only now ask the AI, which looks at the visitor's code.
        busy($("#hint"), "Looking at your code", error, async () => {
            const reply = await help("hint");
            guide(reply.answer + (reply.next ? " " + reply.next : ""));
        });
    });

    /* ---------- editor ---------- */

    function changed() {
        drawGutter();
        state.code[key()] = code.value;
        save();
    }
    code.addEventListener("input", changed);
    code.addEventListener("scroll", () => gutter.scrollTop = code.scrollTop);

    // Tab indents, Enter keeps the indent, Ctrl+Enter runs. Escape then Tab leaves the editor.
    let leaving = false;
    code.addEventListener("keydown", event => {
        if (event.key === "Enter" && (event.ctrlKey || event.metaKey)) { event.preventDefault(); $("#run").click(); return; }
        if (event.key === "Tab" && !event.shiftKey && !leaving) {
            event.preventDefault();
            code.setRangeText("    ", code.selectionStart, code.selectionEnd, "end");
            changed();
        } else if (event.key === "Enter" && !event.isComposing) {
            event.preventDefault();
            const line = code.value.slice(0, code.selectionStart).split("\n").pop();
            code.setRangeText("\n" + /^\s*/.exec(line)[0] + (/[{:(\[]\s*$/.test(line) ? "    " : ""), code.selectionStart, code.selectionEnd, "end");
            changed();
        }
        leaving = event.key === "Escape";
    });

    $("#reset").addEventListener("click", () => {
        if (code.value.trim() !== starter().trim() && !confirm(t("Clear your code for this lesson?"))) return;
        delete state.code[key()];
        save();
        draw();
    });

    /* ---------- questions ---------- */

    const ask = $("#askTutor");
    ask.addEventListener("submit", event => {
        event.preventDefault();
        const question = $("#question").value.trim();
        if (!question) { $("#question").focus(); return; }
        busy($("button", ask), "Thinking", $(".error", ask), async () => {
            const ready = await known(question, state.lang);
            const box = el("div", {class: "stack"}, el("p", {translate: "no"}, el("strong", {}, question)));
            const askAi = async () => box.append(tutorSays(await help("question", question)));
            if (ready) {
                const problem = el("p", {class: "error", role: "alert"});
                const more = el("button", {class: "link", type: "button"}, "That's not it, ask the AI tutor");
                more.addEventListener("click", () => busy(more, "Thinking", problem, async () => { await askAi(); more.remove(); }));
                box.append(tutorSays({answer: ready.answer, example: ready.code}), more, problem);
            } else await askAi();
            $("#answers").prepend(box);
            $("#question").value = "";
        });
    });

    lang.addEventListener("change", () => open(lang.value));
    if (state.explainIn) explainIn.value = state.explainIn;
    explainIn.addEventListener("change", () => { state.explainIn = explainIn.value; save(); });
    if (matchMedia("(max-width: 1000px)").matches) $(".lesson-menu").open = false;

    function fromAddress() {
        const [language, lesson] = location.hash.slice(1).split("/");
        const known = [...lang.options].some(o => o.value === language);
        open(known ? language : state.lang, known && lessonsOf(language).some(l => l.id === lesson) ? lesson : undefined);
    }
    addEventListener("hashchange", fromAddress);

    // A program sent here from another page opens in free practice.
    try {
        const sent = JSON.parse(sessionStorage.getItem("c2j-code"));
        sessionStorage.removeItem("c2j-code");
        if (sent && [...lang.options].some(o => o.value === sent.lang)) {
            state.lesson[sent.lang] = "free";
            state.code[`${sent.lang}/free`] = sent.code;
            history.replaceState(null, "", "#" + sent.lang);
        }
    } catch { /* open as usual */ }
    fromAddress();
})();
