(() => {
    const {$, el, list, post, postOnce, busy, copyButton, remember} = C2J;

    const form = $("#codeForm");
    const code = $("#code");
    const gutter = $(".gutter");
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
    code.addEventListener("input", drawGutter);
    code.addEventListener("scroll", () => gutter.scrollTop = code.scrollTop);

    $("#example").addEventListener("click", () => {
        if (code.value.trim() && !confirm("Replace your code with the example?")) return;
        code.value = EXAMPLE;
        code.dispatchEvent(new Event("input", {bubbles: true}));
    });

    form.addEventListener("submit", event => {
        event.preventDefault();
        busy($("[type=submit]", form), "Reading your code", $(".error", form), async () => {
            const source = code.value;
            const language = form.explainIn.value;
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
            ]),
            askBox(source, language));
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

    function askBox(source, language) {
        const input = el("input", {id: "question", maxLength: 1000, placeholder: "Why do we need try-catch here?"});
        const button = el("button", {class: "button", type: "submit"}, "Ask");
        const error = el("p", {class: "error", role: "alert"});
        const answers = el("div", {class: "stack", "aria-live": "polite"});
        const box = el("form", {class: "ask stack"},
            el("div", {class: "field"}, el("label", {htmlFor: "question"}, "Still confused? Ask about this code"), input), button, error, answers);
        box.addEventListener("submit", event => {
            event.preventDefault();
            busy(button, "Thinking", error, async () => {
                const question = input.value;
                const reply = await post("/api/sanitizer/ask", {code: source, question, explainIn: language});
                answers.prepend(el("div", {class: "finding stack"}, el("h3", {}, question), el("p", {class: "text"}, reply.answer),
                    reply.example ? el("pre", {class: "code-block", tabIndex: 0}, reply.example) : null));
                input.value = "";
            });
        });
        return box;
    }
})();
