/* The tutor that needs no AI: finds common mistakes, compares outputs, explains lines, and looks for the closest answer of ours. */
const C2JHelper = (() => {
    const {el, rich, t, known, busy} = C2J;

    /* ---------- a look at the code ---------- */

    const CHECKS = [
        ["*", /(password|passwd|secret|api_?key|token)\w*\s*[:=]\s*["'][^"'\s]{4,}["']/i, "A password or key is written in the code. Read it from a setting outside the code."],
        ["java", /[=!]=\s*"|"\s*[=!]=/, "Text is compared with ==. In Java use .equals()."],
        ["java javascript typescript csharp cpp c", /<=\s*\w+\.(length|size|Count|Length)\b/, "This loop goes one step too far. The last position is the length minus 1, so use < and not <=."],
        ["java csharp javascript typescript", /catch\s*\([^)]*\)\s*\{\s*\}/, "An empty catch hides the error. At least write it to the log."],
        ["java", /new\s+(FileReader|FileInputStream|BufferedReader|FileWriter|Scanner\s*\(\s*new\s+File)/, "This file must be closed. Open it in try ( ... ) and Java closes it for you.", /try\s*\(/],
        ["java", /(Integer\.parseInt|Double\.parseDouble)\s*\(/, "This stops with NumberFormatException when the text is not a number.", /NumberFormatException|catch\s*\(\s*(Exception|RuntimeException|IllegalArgumentException)/],
        ["java python javascript typescript php csharp", /["'][^"'\n]*\b(SELECT|INSERT INTO|UPDATE|DELETE FROM)\b[^"'\n]*["']\s*(\+|%|\.)\s*\$?\w/i, "SQL is glued together with text. Someone can type SQL into it. Use parameters."],
        ["python", /^\s*except\s*:/m, "except without a name catches everything, even a typo. Name the error, such as except ValueError."],
        ["python", /def \w+\([^)]*=\s*(\[\]|\{\})/, "A list or dictionary as default is shared by all calls. Use None and create it inside."],
        ["python", /[=!]=\s*None\b/, "Compare with None by using is None."],
        ["python", /^\s*(if|elif|while)\s+\w+\s*=\s*[^=\s]/m, "One = stores a value. To compare, write ==."],
        ["python", /^\s*(if|elif|else|for|while|def|class|try|except|finally)\b[^#:\n]*$/m, "This line should end with a colon."],
        ["python", /(int|float)?\binput\([^)]*\)\s*[<>+\-*\/]/, "input() gives text. Put int( ) around it before you calculate.", /(int|float)\(\s*input/],
        ["javascript typescript", /[^=!]==[^=]|!=[^=]/, "== changes the types before it compares. Use ===."],
        ["javascript typescript", /\bvar\s+\w+/, "Use let or const. var ignores blocks and surprises people."],
        ["javascript typescript", /\.innerHTML\s*\+?=\s*(?!["'`]{2})/, "innerHTML runs whatever is inside. For plain text use textContent."],
        ["c cpp", /\bgets\s*\(/, "gets() can write past the end of the array. Use fgets()."],
        ["c", /scanf\s*\(\s*"[^"]*%(d|f|c|lf)[^"]*"\s*,\s*[a-zA-Z]/, "scanf needs the address of the variable. Put & in front of it."],
        ["c cpp", /\bmalloc\s*\(/, "This memory is never given back. Call free() when you are done.", /\bfree\s*\(/],
        ["c cpp java javascript csharp", /\bif\s*\(\s*\w+\s*=\s*[\w"']+\s*\)/, "One = stores a value. To compare, write ==."],
        ["c cpp java javascript csharp", /\b(for|while)\s*\([^;{}]*(;[^;]*;[^)]*)?\)\s*;\s*(\n|\{)/, "There is a semicolon right after the loop, so the loop does nothing."],
        ["sql", /^\s*(delete\s+from|update)\b(?![\s\S]*\bwhere\b)/i, "There is no WHERE, so this changes every row."],
        ["sql", /=\s*null\b/i, "Nothing is ever = NULL. Write IS NULL."]
    ];

    /** The line of a bracket without a partner, or null. Text and comments don't count. */
    function openBracket(text, lang) {
        const clean = text.replace(/\/\*[\s\S]*?\*\//g, m => m.replace(/[^\n]/g, " ")).replace(lang === "python" || lang === "ruby" ? /#.*/g : /\/\/.*/g, "").replace(/(["'`])(?:\\.|(?!\1)[^\\\n])*\1/g, "");
        const pairs = {")": "(", "]": "[", "}": "{"}, open = [];
        let line = 1;
        for (const sign of clean) {
            if (sign === "\n") line++;
            else if ("([{".includes(sign)) open.push([sign, line]);
            else if (pairs[sign]) { if (open.at(-1)?.[0] !== pairs[sign]) return [sign, line]; open.pop(); }
        }
        return open.at(-1) || null;
    }

    /** [[line, what we noticed]] for mistakes that can be seen without running the program. */
    function look(text, lang) {
        const lineOf = at => text.slice(0, at).split("\n").length;
        const found = [];
        const bracket = lang !== "html" && openBracket(text, lang);
        if (bracket) found.push([bracket[1], `The bracket ${bracket[0]} has no partner.`]);
        for (const [langs, sign, say, unless] of CHECKS) {
            if (langs !== "*" && !langs.split(" ").includes(lang)) continue;
            const match = sign.exec(text);
            if (match && !unless?.test(text)) found.push([lineOf(match.index + match[0].search(/\S/)), say]);
        }
        return found;
    }

    /* ---------- a look at the output ---------- */

    const NUMBER = /^-?\d+(\.\d+)?$/;

    /** results are {input, want, got, ok} of every test. Says in one sentence how the first wrong output differs. */
    function differ(results) {
        const bad = results.find(r => !r.ok);
        if (!bad) return "";
        const {got, want, input} = bad, has = got.split("\n"), needs = want.split("\n");
        const squeeze = s => s.replace(/\s+/g, "");
        if (!got) return "Your program printed nothing for this test. Does it reach the line that prints?";
        if (/\b(undefined|None|null|NaN)\b/.test(got) && !/\b(undefined|None|null|NaN)\b/.test(want)) return "You printed something that has no value yet. A variable was never filled, or a function does not give anything back.";
        if (got.toLowerCase() === want.toLowerCase()) return "Almost: only small and capital letters are different.";
        if (squeeze(got) === squeeze(want)) return "Almost: all letters are right, only the spaces or the line breaks are different.";
        if (got.replace(/[^\p{L}\p{N}]/gu, "") === want.replace(/[^\p{L}\p{N}]/gu, "")) return "Almost: only the signs between the words are different, such as a comma, a colon or a minus.";
        if (has.length === needs.length && has.length > 1 && has.every((line, i) => line === needs.at(-1 - i))) return "The lines are right, but the order is exactly the other way round.";
        if (has.length === needs.length && has.length > 1 && [...has].sort().join("\n") === [...needs].sort().join("\n")) return "The lines are right, but they are in the wrong order.";
        if (got.endsWith(want) && /[\s:?>=]$/.test(got.slice(0, -want.length))) return "The answer is right, but something extra stands before it. Print only the answer, no question and no words.";
        if (has.length > needs.length && needs.every(line => has.includes(line))) return "You print more lines than asked. Does a print stand inside the loop that belongs after it?";
        if (has.length < needs.length && has.every((line, i) => line === needs[i])) return `The first lines are right, then ${needs.length - has.length} are missing. Does the loop stop too early?`;
        const given = input.trim().split(/\s+/);
        if (NUMBER.test(want) && NUMBER.test(got)) {
            if (given.length > 1 && given.every(v => NUMBER.test(v)) && got === given.join("")) return "You put the numbers next to each other like text. Turn them into numbers before you add.";
            if (Number(got) === Number(want)) return "The number is right, but it is written in another way. Look at the digits after the point.";
            if (Number(got) === -Number(want)) return "Only the sign is wrong. You subtracted the other way round.";
            if (Math.abs(got - want) === 1 && Number.isInteger(Number(want))) return "You are off by one. Look at where your loop starts and where it stops, and at the first value of your counter.";
            if (!got.includes(".") !== !want.includes(".")) return "One of the two is a whole number and the other is not. Look at your division.";
        }
        const others = results.filter(r => r.ran !== false);
        if (others.length > 1 && others.every(r => r.got === got) && new Set(others.map(r => r.want)).size > 1) return "Your program prints the same for every input. Does it really use the values it reads?";
        if (results[0].ok) return "The first test is right, so your idea works. Look at the input of the wrong test: what is special about it?";
        if (has.length > 1 && has.length === needs.length) return `Line ${has.findIndex((line, i) => line !== needs[i]) + 1} is the first one that is different.`;
        return "";
    }

    /** The same for SQL: both sides are lists of rows. */
    function differRows(got, want, ordered) {
        const text = rows => rows.map(row => JSON.stringify(row));
        if (!got.length) return "Your query finds no rows. Read the condition again with one row in mind.";
        if (got[0].length !== (want[0]?.length ?? got[0].length)) return `You show ${got[0].length} columns, but the task asks for ${want[0].length}.`;
        if (got.length > want.length) return `You show ${got.length} rows, but ${want.length} are right. Something lets too many rows through.`;
        if (got.length < want.length) return `You show ${got.length} rows, but ${want.length} are right. Some rows got lost.`;
        if (ordered && text(got).sort().join() === text(want).sort().join()) return "The rows are right, but the order is not. Look at ORDER BY.";
        if (text(got.map(row => [...row].sort())).sort().join() === text(want.map(row => [...row].sort())).sort().join()) return "The values are right, but the columns stand in another order than in the task.";
        return "The number of rows is right, but some values are different. Compare them row by row.";
    }

    /** Which of our typical mistakes prints exactly this? slips are [what to say, the outputs for every test]. */
    const slip = (slips, outputs) => (slips || []).find(([, wrong]) => JSON.stringify(wrong) === JSON.stringify(outputs))?.[0] || "";

    /* ---------- every line in plain words ---------- */

    /** A sentence such as "Adds [1] to [0]." with the pieces of code put in. */
    const fill = ([sentence, ...values]) => t(sentence).split(/\[(\d)\]/).map((part, i) => i % 2 ? el("code", {translate: "no"}, values[part] ?? "") : part);

    const explained = (code, lang) => el("ol", {class: "line-by-line"}, C2JExplain.program(code.trimEnd(), lang).filter(([text]) => text.trim()).map(([text, said]) =>
        el("li", {}, el("pre", {}, text), said ? el("p", {}, fill(said)) : null)));

    /** A button that opens and closes the explanation of the code it is given. */
    function linesButton(getCode, getLang, place) {
        const button = el("button", {class: "link", type: "button", "aria-expanded": "false"}, "What does each line do?");
        button.addEventListener("click", () => {
            const open = button.getAttribute("aria-expanded") !== "true";
            button.setAttribute("aria-expanded", open);
            button.textContent = open ? "Hide the explanation" : "What does each line do?";
            place.replaceChildren(open ? explained(getCode(), getLang()) : "");
        });
        return button;
    }

    /* ---------- questions ---------- */

    const says = reply => el("div", {class: "bubble mentor stack"}, String(reply.answer).split("\n").filter(Boolean).map(line => el("p", {}, rich(line))),
        reply.example ? el("pre", {class: "code-block", tabIndex: 0}, reply.example) : null,
        reply.next ? el("p", {}, el("strong", {}, "Next: "), rich(reply.next)) : null);

    /** When no AI answers: the Wikipedia article about it, our closest answers, and always a way to go on. problem is the reason the AI gave, or null. */
    async function near(question, topic, show, problem, except) {
        const found = (await C2J.near(question, topic)).filter(f => f.question !== except);
        const article = found.find(f => f.path.startsWith("https:")), own = found.filter(f => f !== article);
        show(el("div", {class: "stack near"},
            problem ? el("p", {class: "help"}, problem.message) : null,
            article ? [el("p", {translate: "no"}, el("strong", {}, article.question)), el("p", {class: "text", translate: "no"}, article.answer), el("a", {href: article.path, rel: "noopener", target: "_blank"}, "Read more on Wikipedia")] : null,
            own.length ? [el("p", {}, "From our lessons, this comes closest:"),
                own.map(f => el("details", {}, el("summary", {}, f.question), says({answer: f.answer, example: f.code}), el("a", {href: f.path}, "More about this")))] : null,
            el("a", {class: article ? "button quiet small" : "button", href: "https://www.google.com/search?" + new URLSearchParams({q: question}), rel: "noopener", target: "_blank"}, "Look it up on Google")));
    }

    /** The button under one of our own answers, for when it was not what the person meant. */
    function more(question, topic, ready, askAi) {
        const box = el("div", {class: "stack"}), wrong = el("p", {class: "error", role: "alert"});
        const button = el("button", {class: "link", type: "button"}, C2J.ai ? "That's not it, ask the AI tutor" : "That's not it, show me others");
        button.addEventListener("click", () => busy(button, "Thinking", wrong, async () => {
            try {
                if (!C2J.ai) throw null;
                await askAi();
            } catch (problem) { await near(question, topic, found => box.replaceChildren(found), problem, ready.question); }
            button.remove();
        }));
        box.append(button, wrong);
        return box;
    }

    /** Our own answer, then the AI if there is one, then our closest answers. Nobody is left with only an error. */
    async function answer(question, topic, askAi) {
        const ready = await known(question, topic);
        const box = el("div", {class: "stack"}, el("p", {translate: "no"}, el("strong", {}, question)));
        const ask = async () => box.append(says(await askAi()));
        if (ready) box.append(says({answer: ready.answer, example: ready.code}), more(question, topic, ready, ask));
        else if (!C2J.ai) await near(question, topic, found => box.append(found), null);
        else try { await ask(); } catch (problem) { await near(question, topic, found => box.append(found), problem); }
        return box;
    }

    return {look, differ, differRows, slip, explained, linesButton, says, near, more, answer};
})();
