(() => {
    const {$, $$, el, list, t, post, postOnce, known, openInTutor, busy, copyButton, remember} = C2J;

    const form = $("#codeForm");
    const code = $("#code");
    const gutter = $(".gutter");
    const explainIn = $("#explainIn");
    const error = $("#codeForm > .error");
    const result = $("#result");

    const EXAMPLE = `import java.io.*;
import java.util.*;

public class MarksReport {

    static String dbPassword = "admin123";

    public static int average(List<Integer> marks) {
        int total = 0;
        for (int i = 0; i <= marks.size(); i++) {
            total = total + marks.get(i);
        }
        return total / marks.size();
    }

    public static List<Integer> read(String file) throws IOException {
        BufferedReader reader = new BufferedReader(new FileReader(file));
        List<Integer> marks = new ArrayList<>();
        String line;
        while ((line = reader.readLine()) != null) {
            marks.add(Integer.parseInt(line));
        }
        return marks;
    }
}`;

    function drawGutter() {
        const count = code.value.split("\n").length;
        gutter.textContent = Array.from({length: count}, (_, i) => i + 1).join("\n");
        gutter.scrollTop = code.scrollTop;
    }

    function goToLine(number) {
        const lines = code.value.split("\n");
        const from = lines.slice(0, number - 1).join("\n").length + (number > 1 ? 1 : 0);
        code.focus();
        code.setSelectionRange(from, from + (lines[number - 1] || "").length);
        code.scrollTop = Math.max(0, (number - 5) * parseFloat(getComputedStyle(code).lineHeight));
    }

    /** Tab indents. Escape then Tab leaves the editor, so keyboard users are not trapped. */
    function indentWithTab(area) {
        let leaving = false;
        area.addEventListener("keydown", event => {
            if (event.key === "Tab" && !event.shiftKey && !leaving) {
                event.preventDefault();
                area.setRangeText("    ", area.selectionStart, area.selectionEnd, "end");
                area.dispatchEvent(new Event("input", {bubbles: true}));
            }
            leaving = event.key === "Escape";
        });
    }

    remember(form, "code");
    drawGutter();
    indentWithTab(code);
    let pause;
    code.addEventListener("input", () => { drawGutter(); clearTimeout(pause); pause = setTimeout(quickLook, 500); });
    code.addEventListener("scroll", () => gutter.scrollTop = code.scrollTop);

    $("#example").addEventListener("click", () => {
        if (code.value.trim() && !confirm(t("Replace your code with the example?"))) return;
        code.value = EXAMPLE;
        code.dispatchEvent(new Event("input", {bubbles: true}));
    });

    form.addEventListener("submit", event => {
        event.preventDefault();
        busy($("[type=submit]", form), "Reading your code", error, async () => {
            const source = code.value;
            if (!C2J.ai) {
                if (!source.trim()) throw new Error("Write or paste some code first.");
                result.replaceChildren(ownReview());
                result.scrollIntoView({block: "start"});
                return;
            }
            const language = explainIn.value;
            const review = await postOnce("/api/sanitizer/analyze", {
                code: source, goal: form.goal.value, explainIn: language, deep: form.depth.value === "deep"
            });
            show(review, source, language);
        });
    });

    const lineButton = line => line > 0 && el("button", {class: "link", type: "button", onclick: () => goToLine(line)}, `Line ${line}`);

    function show(review, source, language) {

        const exceptions = review.exceptions || [];
        const issues = review.issues || [];

        const inside = el("div", {class: "stack"},
            el("p", {class: "text"}, review.summary),
            (review.parts || []).map(part => el("div", {class: "finding"},
                el("header", {}, el("h3", {}, part.name), el("span", {class: "tag"}, part.kind)),
                el("p", {}, part.meaning))));

        const labels = {possible: "Not handled", thrown: "Thrown here", handled: "Already handled"};
        const exceptionTab = el("div", {},
            exceptions.length ? null : el("p", {}, "We did not find any exceptions in this code."),
            exceptions.map(item => el("div", {class: "finding"},
                el("header", {}, el("h3", {}, item.name), el("span", {class: `tag ${item.status}`}, labels[item.status] || item.status), lineButton(item.line)),
                el("p", {}, el("strong", {}, "When: "), item.when),
                el("p", {}, el("strong", {}, "What to do: "), item.fix))));

        const issueTab = el("div", {},
            issues.length ? null : el("p", {}, "No problems found. Nice work."),
            issues.map(item => el("div", {class: "finding"},
                el("header", {}, el("h3", {}, item.title), el("span", {class: `tag ${item.severity}`}, `${item.severity} priority`),
                    el("span", {class: "tag"}, item.category), lineButton(item.line)),
                el("p", {}, item.why),
                el("p", {}, el("strong", {}, "Fix: "), item.fix))));

        const bullets = review.resumeBullets || [];
        const resumeTab = el("div", {class: "stack"},
            bullets.length
                ? [el("p", {}, "If you wrote this code, you can use these lines in your resume."), list(bullets), copyButton(() => bullets.join("\n"))]
                : el("p", {}, "This piece is too small to say much on a resume. Try a bigger part of your project."));

        result.replaceChildren(
            el("h2", {}, review.language || "Your code"),
            tabs([
                ["What's inside", inside],
                ["Exceptions", exceptionTab, exceptions.length],
                ["Problems", issueTab, issues.length],
                ["Your turn", practice(review.challenge, source, language)],
                ["Better code", betterCode(review)],
                ["For my resume", resumeTab]
            ]));
        result.scrollIntoView({block: "start"});
    }

    function tabs(items) {
        const buttons = items.map(([name, , count], i) => el("button", {
            type: "button", role: "tab", id: `tab-${i}`, "aria-controls": `panel-${i}`, "aria-selected": String(i === 0),
            tabIndex: i ? -1 : 0
        }, name, count ? el("b", {}, String(count)) : null));
        const panels = items.map(([, content], i) => el("div", {role: "tabpanel", id: `panel-${i}`, "aria-labelledby": `tab-${i}`, hidden: i > 0}, content));

        const open = index => {
            buttons.forEach((button, i) => {
                button.setAttribute("aria-selected", i === index);
                button.tabIndex = i === index ? 0 : -1;
                panels[i].hidden = i !== index;
            });
        };
        buttons.forEach((button, i) => {
            button.addEventListener("click", () => open(i));
            button.addEventListener("keydown", event => {
                const step = {ArrowRight: 1, ArrowLeft: -1}[event.key];
                if (!step) return;
                const next = (i + step + buttons.length) % buttons.length;
                open(next);
                buttons[next].focus();
            });
        });
        return el("div", {class: "stack"}, el("div", {class: "choices tabs", role: "tablist", "aria-label": "Results"}, buttons), panels);
    }

    function practice(challenge, source, language) {
        if (!challenge?.task) return el("p", {}, "Nothing to practise here. Your code is already in good shape.");

        const attempt = el("textarea", {class: "code-input", id: "attempt", value: source, maxLength: 30000});
        attempt.spellcheck = false;
        indentWithTab(attempt);
        const hints = challenge.hints || [];
        const shown = el("ol", {});
        const hintButton = el("button", {class: "button quiet", type: "button", hidden: !hints.length}, "Give me a hint");
        hintButton.addEventListener("click", () => {
            shown.append(el("li", {}, hints[shown.children.length]));
            if (shown.children.length === hints.length) hintButton.hidden = true;
            else hintButton.textContent = "One more hint";
        });

        const error = el("p", {class: "error", role: "alert"});
        const feedback = el("div", {"aria-live": "polite"});
        const check = el("button", {class: "button", type: "button"}, "Check my version");
        check.addEventListener("click", () => busy(check, "Checking", error, async () => {
            const reply = await post("/api/sanitizer/check", {code: source, task: challenge.task, attempt: attempt.value, explainIn: language});
            feedback.replaceChildren(el("div", {class: `verdict stack ${reply.solved ? "good" : ""}`},
                el("h3", {}, reply.solved ? "You did it" : "Not there yet"),
                el("p", {}, reply.verdict),
                reply.goodPoints?.length ? list(reply.goodPoints, "ticks") : null,
                reply.toFix?.length ? [el("strong", {}, "Still to fix"), list(reply.toFix)] : null,
                !reply.solved && reply.nextHint ? el("p", {}, el("strong", {}, "Hint: "), reply.nextHint) : null));
        }));

        return el("div", {class: "stack"},
            el("h3", {}, "Try this fix yourself"),
            el("p", {class: "text"}, challenge.task),
            shown,
            el("div", {class: "field"}, el("label", {htmlFor: "attempt"}, "Your version"), attempt),
            el("div", {class: "actions"}, check, hintButton),
            error, feedback);
    }

    function betterCode(review) {
        const answer = el("div", {class: "stack", hidden: true},
            el("pre", {class: "code-block", tabIndex: 0}, review.improvedCode),
            copyButton(() => review.improvedCode, "Copy code"),
            review.changes?.length ? [el("h3", {}, "What changed and why"), list(review.changes)] : null);
        const gate = el("div", {class: "stack"},
            el("p", {}, "You'll remember the fix better if you try it first in \"Your turn\". Ready to compare?"),
            el("button", {class: "button", type: "button", onclick: () => { gate.hidden = true; answer.hidden = false; }}, "Show the better code"));
        return el("div", {}, gate, answer);
    }

    /* ---------- quick look: common mistakes, found here without AI ---------- */

    const NAMES = {java: "Java", python: "Python", javascript: "JavaScript", typescript: "TypeScript", c: "C", cpp: "C++", csharp: "C#", sql: "SQL", go: "Go", rust: "Rust", php: "PHP", ruby: "Ruby", swift: "Swift", html: "HTML"};
    const SIGNS = [
        ["php", /<\?php/], ["html", /^\s*<(!doctype|html|div|body|head)/i], ["csharp", /\busing System\b|Console\.Write/], ["cpp", /#include\s*<(iostream|vector|string|bits|map|algorithm)>|std::|cout\s*<</],
        ["c", /#include\s*<\w+\.h>|\bprintf\s*\(/], ["java", /\b(public|private|protected|static)\s+[\w<>\[\]]+\s+\w+\s*\(|System\.out|import java|public class/], ["go", /^package \w+|\bfunc \w+\(.*\)\s*\w*\s*\{|fmt\./m],
        ["rust", /\bfn \w+|println!/], ["swift", /\bimport (Foundation|UIKit|SwiftUI)|\bguard let\b/], ["sql", /^\s*(select|insert|update|delete|create table|with)\b/i],
        ["typescript", /:\s*(string|number|boolean)\b|\binterface \w+ \{/], ["javascript", /\b(const|let|var)\s+\w+|=>|console\.log|function\s*\w*\(/], ["ruby", /^\s*(puts |def \w+\s*$|end\s*$)/m], ["python", /^\s*(def |import |from \w+ import|print\(|for \w+ in |if .*:\s*$|class \w+.*:\s*$|\w+ = )/m]];
    const noticed = found => found.length ? [el("p", {}, "We noticed this right away:"), el("ul", {}, found.slice(0, 6).map(([line, say]) => el("li", {}, lineButton(line), " ", el("span", {}, say))))]
        : el("p", {}, "No common mistake at first sight.");

    /** What we can say about the code without an AI: common mistakes, and what each line does. */
    function ownReview() {
        const lang = languageOf(code.value);
        return el("div", {class: "stack"}, el("h2", {}, NAMES[lang] || "Your code"), noticed(C2JHelper.look(code.value, lang)),
            el("h3", {}, "What does each line do?"), C2JHelper.explained(code.value, lang));
    }

    const languageOf = text => SIGNS.find(([, sign]) => sign.test(text))?.[0] || "";

    function quickLook() {
        const text = code.value, lang = languageOf(text), box = $("#quick");
        $("#run").hidden = Boolean(text.trim()) && !NAMES[lang];
        if (text.trim().length < 15) { box.replaceChildren(el("p", {class: "help"}, "Any programming language works. Don't paste real passwords, keys or private company code.")); return; }
        const found = C2JHelper.look(text, lang);
        box.replaceChildren(
            el("p", {}, el("strong", {}, lang ? `${NAMES[lang]}, ${text.trimEnd().split("\n").length} lines.` : `${text.trimEnd().split("\n").length} lines.`), " ",
                el("span", {}, found.length ? "We noticed this right away:" : "No common mistake at first sight.")),
            found.length ? el("ul", {}, found.slice(0, 6).map(([line, say]) => el("li", {}, lineButton(line), " ", el("span", {}, say)))) : "");
    }

    /* ---------- run ---------- */

    const files = {...$("#studio").dataset};
    const output = $("#output");
    $("#run").addEventListener("click", () => busy($("#run"), "Running", error, async () => {
        const lang = languageOf(code.value);
        if (!code.value.trim()) throw new Error("Write or paste some code first.");
        if (lang === "html") { openInTutor("html", code.value); return; }
        const say = text => { output.hidden = false; output.replaceChildren(el("p", {}, text)); };
        const result = await C2JRun.run(lang, code.value, "", files, say).catch(problem => { output.hidden = true; throw problem; });
        output.hidden = false;
        output.replaceChildren(...[result.output && el("pre", {}, result.output), result.error && el("pre", {class: result.ok ? "" : "bad"}, result.error),
            !result.output && !result.error && el("p", {}, "It ran without an error, but printed nothing."),
            result.error && !result.ok && C2JCoder.explain(result.error) && el("p", {class: "said"}, C2JCoder.explain(result.error)),
            C2J.ai && result.error && !result.ok && el("button", {class: "button quiet small", type: "button", onclick: () => ask("Explain this error and how to fix it: " + result.error.slice(-600), "What does this error mean?")}, "Explain this error")].filter(Boolean));
    }));

    /* ---------- ask anything ---------- */

    const question = $("#question");
    const talk = $("#talk");
    let last = null;

    /** Lines the visitor has marked in the editor, as " (lines 3 to 7)". */
    function marked() {
        const {selectionStart: from, selectionEnd: to, value} = code;
        if (from === to) return "";
        const line = at => value.slice(0, at).split("\n").length;
        return ` (lines ${line(from)} to ${line(to)})`;
    }

    async function ask(text, shown = text) {
        const button = $("#askCode button");
        busy(button, "Thinking", $("#askError"), async () => {
            if (!text.trim()) { question.focus(); return; }
            // "What is a constructor?" is answered from our own notes. Only questions about this code go to the AI.
            const ready = shown === question.value.trim() && !marked() ? await known(text, languageOf(code.value)) : null;
            if (!ready && !code.value.trim()) { C2J.ask(text); return; } // without code it is a question like any other
            const mine = el("div", {class: "bubble me"}, shown + marked());
            talk.append(mine);
            if (!C2J.ai && shown !== question.value.trim()) {
                const lang = languageOf(code.value), lines = text.startsWith("Explain this code line");
                talk.append(el("div", {class: "bubble mentor stack"}, lines ? C2JHelper.explained(code.value, lang) : noticed(C2JHelper.look(code.value, lang))));
                if (!lines) $("#run").click();
                return;
            }
            const askAi = async () => {
                const reply = await post("/api/sanitizer/ask", {code: code.value, question: text + marked(), explainIn: explainIn.value, previousQuestion: last?.question, previousAnswer: last?.answer});
                last = {question: text.slice(0, 900), answer: reply.answer.slice(0, 1500)};
                answer(reply);
            };
            try {
                if (ready) answer({answer: ready.answer, example: ready.code}, C2JHelper.more(text, languageOf(code.value), ready, askAi));
                else try { if (!C2J.ai) throw new Error("no AI here"); await askAi(); } catch (problem) { await C2JHelper.near(text, languageOf(code.value), box => talk.append(el("div", {class: "bubble mentor stack"}, box)), C2J.ai ? problem : null); }
                question.value = "";
                question.placeholder = t("Ask more about this, or something new");
            } catch (problem) { mine.remove(); throw problem; }
        });
    }

    function answer(reply, extra) {
        const bubble = el("div", {class: "bubble mentor stack"}, el("p", {class: "text"}, reply.answer),
            reply.example ? [el("pre", {class: "code-block", tabIndex: 0}, reply.example), el("div", {class: "actions"}, copyButton(() => reply.example, "Copy code"),
                NAMES[languageOf(reply.example)] ? el("button", {class: "link", type: "button", onclick: () => openInTutor(languageOf(reply.example), reply.example)}, "Try it in the tutor") : null)] : null, extra);
        talk.append(bubble);
        bubble.scrollIntoView({block: "nearest"});
    }

    $("#askCode").addEventListener("submit", event => { event.preventDefault(); ask(question.value.trim()); });
    question.addEventListener("keydown", event => {
        if (event.key === "Enter" && !event.shiftKey && !event.isComposing) { event.preventDefault(); ask(question.value.trim()); }
    });
    $$("#ideas button").forEach(button => button.addEventListener("click", () => ask(button.dataset.ask, button.textContent)));

    // These two we can do ourselves. The others need an AI.
    if (!C2J.ai) $$("#ideas button").forEach(button => button.hidden = !/^(Explain this code line|Why does this code)/.test(button.dataset.ask));

    quickLook();
})();
